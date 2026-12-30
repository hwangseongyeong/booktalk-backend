package com.booktalk.domain.meeting;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.meeting.chat.MeetingChatMessage;
import com.booktalk.domain.meeting.chat.MeetingChatMessageRepository;
import com.booktalk.domain.meeting.chat.dto.MeetingChatMessageResponse;
import com.booktalk.domain.meeting.chat.realtime.ChatMessageCreatedEvent;
import com.booktalk.domain.meeting.dto.MeetingBookHistoryResponse;
import com.booktalk.domain.meeting.dto.MeetingCreateRequest;
import com.booktalk.domain.meeting.dto.MeetingDetailResponse;
import com.booktalk.domain.meeting.dto.MeetingResponse;
import com.booktalk.domain.meeting.dto.MeetingUpdateRequest;
import com.booktalk.domain.user.User;
import com.booktalk.global.common.ObjectionableTextFilter;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingService {

	private static final int DEFAULT_CAPACITY = 6;
	private static final int DEFAULT_RECRUIT_DAYS = 7;

	private final MeetingRepository meetingRepository;
	private final MeetingMemberRepository meetingMemberRepository;
	private final BookRepository bookRepository;
	private final CurrentUserResolver currentUserResolver;
	private final MeetingBookRepository meetingBookRepository;
	private final MeetingChatMessageRepository chatRepository;
	private final ApplicationEventPublisher eventPublisher;

	/** 모임 생성. 생성자(host)가 역할 구분 없이 첫 멤버가 된다. */
	@Transactional
	public MeetingResponse create(MeetingCreateRequest request) {
		ObjectionableTextFilter.check(request.name(), request.description());
		User host = currentUserResolver.getCurrentUser();
		Book book = bookRepository.findById(request.bookId())
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 책입니다. id=" + request.bookId()));

		Meeting.ReadingMode mode = parseReadingMode(request.readingMode());
		Meeting.Visibility visibility = parseVisibility(request.visibility());

		int capacity = request.capacity() != null ? request.capacity() : DEFAULT_CAPACITY;
		if (capacity < 1) {
			throw new IllegalArgumentException("정원은 1명 이상이어야 합니다.");
		}
		LocalDate deadline = request.recruitDeadline() != null
				? request.recruitDeadline()
				: LocalDate.now().plusDays(DEFAULT_RECRUIT_DAYS);

		Meeting meeting = Meeting.builder()
				.host(host)
				.book(book)
				.name(request.name().strip())
				.description(request.description())
				.readingMode(mode)
				.visibility(visibility)
				.capacity(capacity)
				.recruitDeadline(deadline)
				.build();

		MeetingMember hostMember = MeetingMember.builder()
				.meeting(meeting)
				.user(host)
				.build();
		meeting.addMember(hostMember); // cascade로 모임과 함께 저장된다

		Meeting saved = meetingRepository.save(meeting);
		meetingBookRepository.save(MeetingBook.start(saved, book)); // 함께 읽은 책 첫 이력
		return MeetingResponse.from(saved, host);
	}

	/** 공개 모임 목록. 비공개(PRIVATE) 모임은 숨긴다. status=RECRUITING|ONGOING|CLOSED 필터, 생략/ALL이면 전체. */
	public List<MeetingResponse> getMeetings(String status) {
		User me = currentUserResolver.getCurrentUser();

		List<Meeting> meetings = (status == null || status.isBlank() || status.equalsIgnoreCase("ALL"))
				? meetingRepository.findByVisibilityOrderByIdDesc(Meeting.Visibility.PUBLIC)
				: meetingRepository.findByVisibilityAndStatusOrderByIdDesc(Meeting.Visibility.PUBLIC, parseStatus(status));

		return meetings.stream()
				.map(meeting -> MeetingResponse.from(meeting, me))
				.toList();
	}

	/** 내가 참여 중인 모임 목록(상단 '참여 중인 모임'). */
	public List<MeetingResponse> getJoinedMeetings() {
		User me = currentUserResolver.getCurrentUser();

		return meetingMemberRepository.findByUserOrderByMeetingIdDesc(me).stream()
				.map(member -> MeetingResponse.from(member.getMeeting(), me))
				.toList();
	}

	public MeetingDetailResponse getMeeting(Long id) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingOrThrow(id);
		return detail(meeting, me);
	}

	/** 초대 토큰으로 모임 미리보기(참여 전 수락 화면용). */
	public MeetingDetailResponse getByInviteToken(String token) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingByTokenOrThrow(token);
		return MeetingDetailResponse.from(meeting, me);
	}

	/** 공개 모임 직접 참여. 비공개(PRIVATE) 모임은 초대 토큰으로만 참여할 수 있다. */
	@Transactional
	public MeetingResponse join(Long id) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingOrThrow(id);

		if (!meeting.isPublic()) {
			throw new IllegalStateException("초대 링크로만 참여할 수 있는 모임입니다.");
		}

		return addMember(meeting, me);
	}

	/** 초대 토큰으로 모임 참여. 공개/비공개 모두 가능하다(유효한 토큰 링크 필요). */
	@Transactional
	public MeetingResponse joinByInviteToken(String token) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingByTokenOrThrow(token);
		return addMember(meeting, me);
	}

	/** 참여 가능 여부를 검증하고 멤버로 추가한다. */
	private MeetingResponse addMember(Meeting meeting, User me) {
		if (meeting.getStatus() == Meeting.MeetingStatus.CLOSED) {
			throw new IllegalStateException("종료된 모임입니다.");
		}
		if (meetingMemberRepository.existsByMeetingAndUser(meeting, me)) {
			throw new IllegalStateException("이미 참여 중인 모임입니다.");
		}
		if (meeting.isFull()) {
			throw new IllegalStateException("정원이 가득 찬 모임입니다.");
		}

		MeetingMember member = MeetingMember.builder()
				.meeting(meeting)
				.user(me)
				.build();
		meeting.addMember(member);
		meetingMemberRepository.save(member);

		return MeetingResponse.from(meeting, me);
	}

	/** 공개 범위 전환(host만). 비공개로 바꾸면 목록에서 숨겨지고 초대 토큰으로만 참여할 수 있다. */
	@Transactional
	public MeetingDetailResponse changeVisibility(Long id, String visibility) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingOrThrow(id);

		if (!meeting.isHostedBy(me)) {
			throw new IllegalStateException("모임 생성자만 공개 범위를 변경할 수 있습니다.");
		}

		meeting.changeVisibility(parseVisibility(visibility));
		return MeetingDetailResponse.from(meeting, me);
	}

	/** 초대 토큰 재발급(host만). 기존 초대 링크는 즉시 무효화된다. */
	@Transactional
	public MeetingDetailResponse reissueInviteToken(Long id) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingOrThrow(id);

		if (!meeting.isHostedBy(me)) {
			throw new IllegalStateException("모임 생성자만 초대 링크를 재발급할 수 있습니다.");
		}

		meeting.reissueInviteToken();
		return MeetingDetailResponse.from(meeting, me);
	}

	/** 모임 나가기. 생성자(host)는 나갈 수 없다(모임을 종료해야 함). */
	@Transactional
	public void leave(Long id) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingOrThrow(id);

		// 호스트가 나가면 모임을 종료한다(별도 '모임 종료' 없이 '나가기'로 통합).
		if (meeting.isHostedBy(me)) {
			if (meeting.getStatus() != Meeting.MeetingStatus.CLOSED) {
				closeWithMessage(meeting, me);
			}
			return;
		}

		MeetingMember member = meetingMemberRepository.findByMeetingAndUser(meeting, me)
				.orElseThrow(() -> new IllegalStateException("참여하지 않은 모임입니다."));

		meeting.getMembers().remove(member);
		meetingMemberRepository.delete(member);
	}

	/** 모집 → 진행 중 전환(생성자만). */
	@Transactional
	public MeetingResponse start(Long id) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingOrThrow(id);

		if (!meeting.isHostedBy(me)) {
			throw new IllegalStateException("모임 생성자만 진행을 시작할 수 있습니다.");
		}
		if (meeting.getStatus() != Meeting.MeetingStatus.RECRUITING) {
			throw new IllegalStateException("모집 중인 모임만 진행을 시작할 수 있습니다.");
		}

		meeting.start();
		return MeetingResponse.from(meeting, me);
	}

	/** 모임 종료(생성자만). 모집 중/진행 중 모임을 CLOSED로 전환한다. */
	@Transactional
	public MeetingResponse close(Long id) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingForUpdate(id);

		if (!meeting.isHostedBy(me)) {
			throw new IllegalStateException("모임 생성자만 모임을 종료할 수 있습니다.");
		}
		if (meeting.getStatus() == Meeting.MeetingStatus.CLOSED) {
			throw new IllegalStateException("이미 종료된 모임입니다.");
		}

		closeWithMessage(meeting, me);
		return MeetingResponse.from(meeting, me);
	}

	/** 모임 이름·소개 수정(모임장만). */
	@Transactional
	public MeetingDetailResponse updateInfo(Long id, MeetingUpdateRequest request) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingForUpdate(id);
		if (!meeting.isHostedBy(me)) {
			throw new IllegalStateException("모임 소개는 모임장만 고칠 수 있어요.");
		}
		if (meeting.getStatus() == Meeting.MeetingStatus.CLOSED) {
			throw new IllegalStateException("끝난 모임이에요.");
		}
		String name = request.name() != null ? request.name().strip() : null;
		if (name != null && name.isEmpty()) {
			throw new IllegalArgumentException("모임 이름을 입력해주세요.");
		}
		String description = request.description() != null ? request.description().strip() : null;
		ObjectionableTextFilter.check(name, description);
		meeting.updateInfo(name, description);
		return detail(meeting, me);
	}

	/**
	 * 모임장 넘기기(모임장만). 새 모임장은 이 모임의 다른 멤버여야 한다.
	 * 채팅에 'A님이 B님에게 모임장을 넘겼어요' 시스템 메시지를 남긴다.
	 */
	@Transactional
	public MeetingDetailResponse transferHost(Long id, Long newHostUserId) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getMeetingForUpdate(id);
		if (!meeting.isHostedBy(me)) {
			throw new IllegalStateException("모임장만 모임장을 넘길 수 있어요.");
		}
		if (meeting.getStatus() == Meeting.MeetingStatus.CLOSED) {
			throw new IllegalStateException("끝난 모임이에요.");
		}
		if (me.getId().equals(newHostUserId)) {
			throw new IllegalArgumentException("지금 모임장이에요. 다른 멤버를 골라주세요.");
		}
		User newHost = meeting.getMembers().stream()
				.map(MeetingMember::getUser)
				.filter(u -> u.getId().equals(newHostUserId))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("이 모임의 멤버에게만 넘길 수 있어요."));

		meeting.changeHost(newHost);
		postSystemMessage(meeting, me, MeetingChatMessage.TYPE_HOST_CHANGE,
				me.getNickname() + "님이 " + newHost.getNickname() + "님에게 모임장을 넘겼어요");
		return detail(meeting, me);
	}

	/**
	 * 모임 끝내기 + 지금 읽던 책 이력 종료 + 채팅에 'B님이 모임을 끝냈어요'.
	 * 모임장이 끝내기·나가기·탈퇴할 때 모두 이 경로를 쓴다(UserService.withdraw 포함).
	 */
	@Transactional
	public void closeWithMessage(Meeting meeting, User me) {
		if (meeting.getStatus() == Meeting.MeetingStatus.CLOSED) {
			return;
		}
		meeting.close();
		meetingBookRepository.findByMeetingAndEndedAtIsNull(meeting).forEach(MeetingBook::end);
		postSystemMessage(meeting, me, MeetingChatMessage.TYPE_MEETING_CLOSE, me.getNickname() + "님이 모임을 끝냈어요");
	}

	/** 시스템 메시지를 저장하고 커밋 후 참여자에게 실시간 전송한다. */
	private void postSystemMessage(Meeting meeting, User actor, String type, String content) {
		MeetingChatMessage saved = chatRepository.save(MeetingChatMessage.system(meeting, actor, type, content));
		MeetingChatMessageResponse response = MeetingChatMessageResponse.from(saved, actor.getId(), List.of());
		eventPublisher.publishEvent(new ChatMessageCreatedEvent(meeting.getId(), response));
	}

	/** 상세 응답 + 함께 읽은 책 이력. */
	private MeetingDetailResponse detail(Meeting meeting, User me) {
		List<MeetingBookHistoryResponse> books = meetingBookRepository.findByMeetingOrderByStartedAtAscIdAsc(meeting)
				.stream().map(MeetingBookHistoryResponse::from).toList();
		return MeetingDetailResponse.from(meeting, me, books);
	}

	// ---------- 내부 헬퍼 ----------
	private Meeting getMeetingForUpdate(Long id) {
		return meetingRepository.findByIdForUpdate(id)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 모임입니다. id=" + id));
	}

	private Meeting getMeetingOrThrow(Long id) {
		return meetingRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 모임입니다. id=" + id));
	}

	private Meeting getMeetingByTokenOrThrow(String token) {
		return meetingRepository.findByInviteToken(token)
				.orElseThrow(() -> new IllegalArgumentException("유효하지 않은 초대 링크입니다."));
	}

	private Meeting.ReadingMode parseReadingMode(String value) {
		try {
			return Meeting.ReadingMode.valueOf(value.toUpperCase());
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new IllegalArgumentException("읽는 방식(readingMode)은 TOGETHER 또는 SOLO 여야 합니다.");
		}
	}

	private Meeting.MeetingStatus parseStatus(String value) {
		try {
			return Meeting.MeetingStatus.valueOf(value.toUpperCase());
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new IllegalArgumentException("status는 RECRUITING, ONGOING, CLOSED, ALL 중 하나여야 합니다.");
		}
	}

	/** 공개 범위. 생략 시 PUBLIC(공개). */
	private Meeting.Visibility parseVisibility(String value) {
		if (value == null || value.isBlank()) {
			return Meeting.Visibility.PUBLIC;
		}
		try {
			return Meeting.Visibility.valueOf(value.toUpperCase());
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("visibility는 PUBLIC 또는 PRIVATE 여야 합니다.");
		}
	}
}
