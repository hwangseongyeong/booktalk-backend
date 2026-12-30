package com.booktalk.domain.meeting.chat;

import com.booktalk.domain.block.UserBlockRepository;
import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingBook;
import com.booktalk.domain.meeting.MeetingBookRepository;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.meeting.MeetingRepository;
import com.booktalk.domain.meeting.chat.dto.MeetingChatMessageResponse;
import com.booktalk.domain.meeting.chat.dto.MeetingChatReactRequest;
import com.booktalk.domain.meeting.chat.dto.MeetingChatReactionsResponse;
import com.booktalk.domain.meeting.chat.dto.MeetingChatSendRequest;
import com.booktalk.domain.meeting.chat.dto.MeetingNextBookRequest;
import com.booktalk.domain.meeting.chat.realtime.ChatMessageCreatedEvent;
import com.booktalk.domain.meeting.chat.realtime.ChatMessageDeletedEvent;
import com.booktalk.domain.meeting.chat.realtime.ChatReactionChangedEvent;
import com.booktalk.domain.notification.NotificationService;
import com.booktalk.domain.user.User;
import com.booktalk.global.common.ObjectionableTextFilter;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingChatService {

	/** 리액션으로 허용되는 이모지(프런트 고정 팔레트와 동일). */
	private static final Set<String> ALLOWED_REACTIONS = Set.of("👍", "❤️", "😂", "😮", "😢");

	/** 리액션 폴링 시 조회할 최근 메시지 윈도우 크기(최신 id 기준 N개). 전체 히스토리 스캔 방지. */
	private static final int REACTION_POLL_WINDOW = 300;

	private final MeetingRepository meetingRepository;
	private final MeetingMemberRepository meetingMemberRepository;
	private final MeetingChatMessageRepository chatRepository;
	private final MeetingChatReactionRepository reactionRepository;
	private final BookRepository bookRepository;
	private final MeetingBookRepository meetingBookRepository;
	private final CurrentUserResolver currentUserResolver;
	private final ApplicationEventPublisher eventPublisher;
	private final NotificationService notificationService;
	private final UserBlockRepository userBlockRepository;

	/** 모임 메시지 목록. afterId가 있으면 그 이후의 새 메시지만(폴링). 참여자만 조회 가능. 내가 차단한 사람의 메시지는 뺀다. */
	public List<MeetingChatMessageResponse> getMessages(Long meetingId, Long afterId) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getParticipatingMeeting(meetingId, me);

		List<MeetingChatMessage> messages = (afterId != null)
				? chatRepository.findByMeetingAndIdGreaterThanAndDeletedFalseOrderByIdAsc(meeting, afterId)
				: chatRepository.findByMeetingAndDeletedFalseOrderByIdAsc(meeting);

		// 시스템 메시지(다음 책·모임장 변경 등)는 모임 진행 정보라 차단해도 보인다
		Set<Long> blockedIds = userBlockRepository.findBlockedIds(me.getId());
		if (!blockedIds.isEmpty()) {
			messages = messages.stream()
					.filter(m -> !MeetingChatMessage.TYPE_TEXT.equals(m.getMessageType())
							|| !blockedIds.contains(m.getUser().getId()))
					.toList();
		}

		Map<Long, List<MeetingChatReaction>> reactionsByMessage = loadReactions(messages);

		return messages.stream()
				.map(m -> MeetingChatMessageResponse.from(
						m, me.getId(), reactionsByMessage.getOrDefault(m.getId(), List.of())))
				.toList();
	}

	/**
	 * 다음 책 정하기(모임장만). 모임 책을 바꾸고, 채팅에 '『이전 책』 끝 / 다음 책 정함 / 『새 책』 시작' 시스템 메시지를 남긴다.
	 * 시스템 메시지는 일반 메시지처럼 실시간으로 전달돼 멤버들의 새 톡 표시(알림 역할)도 켠다.
	 */
	@Transactional
	public MeetingChatMessageResponse changeBook(Long meetingId, MeetingNextBookRequest request) {
		User me = currentUserResolver.getCurrentUser();
		// 연타해도 한 번만 반영되도록 모임 행을 잠그고 읽는다
		Meeting meeting = meetingRepository.findByIdForUpdate(meetingId)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 모임입니다. id=" + meetingId));
		if (!meetingMemberRepository.existsByMeetingAndUser(meeting, me)) {
			throw new IllegalStateException("참여 중인 모임에서만 대화할 수 있습니다.");
		}

		if (!meeting.isHostedBy(me)) {
			throw new IllegalStateException("다음 책은 모임장만 정할 수 있어요.");
		}
		if (meeting.getStatus() == Meeting.MeetingStatus.CLOSED) {
			throw new IllegalStateException("끝난 모임이에요.");
		}
		Book next = bookRepository.findById(request.bookId())
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 책입니다. id=" + request.bookId()));
		Book prev = meeting.getBook();
		if (prev.getId().equals(next.getId())) {
			throw new IllegalArgumentException("지금 읽고 있는 책이에요. 다른 책을 골라주세요.");
		}

		meeting.changeBook(next);
		// 함께 읽은 책 이력: 지금 책을 끝내고 새 책을 시작
		meetingBookRepository.findByMeetingAndEndedAtIsNull(meeting).forEach(MeetingBook::end);
		meetingBookRepository.save(MeetingBook.start(meeting, next));
		MeetingChatMessage saved = chatRepository.save(
				MeetingChatMessage.bookChange(meeting, me, prev.getTitle(), next.getTitle()));

		MeetingChatMessageResponse response = MeetingChatMessageResponse.from(saved, me.getId(), List.of());
		eventPublisher.publishEvent(new ChatMessageCreatedEvent(meetingId, response));
		return response;
	}

	/** 메시지 전송. 참여자만 가능. */
	@Transactional
	public MeetingChatMessageResponse send(Long meetingId, MeetingChatSendRequest request) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getParticipatingMeeting(meetingId, me);
		if (meeting.getStatus() == Meeting.MeetingStatus.CLOSED) {
			throw new IllegalStateException("끝난 모임이에요. 글을 올릴 수 없어요.");
		}

		String content = request.content() != null ? request.content().strip() : null;
		boolean hasContent = content != null && !content.isEmpty();

		String attachmentUrl = trimToNull(request.attachmentUrl());
		boolean hasAttachment = attachmentUrl != null;
		// javascript: 같은 위험 스킴을 막고, 우리 업로드가 돌려준 경로/URL 형태만 허용한다.
		if (hasAttachment && !attachmentUrl.matches("(/|https?://).+")) {
			throw new IllegalArgumentException("첨부 URL이 올바르지 않습니다.");
		}

		if (!hasContent && !hasAttachment) {
			throw new IllegalArgumentException("메시지를 입력해주세요.");
		}
		ObjectionableTextFilter.check(content, request.attachmentName());

		// 첨부 유형은 IMAGE/FILE만. 미지정이거나 알 수 없는 값이면 FILE로 간주.
		String attachmentType = hasAttachment
				? ("IMAGE".equalsIgnoreCase(request.attachmentType()) ? "IMAGE" : "FILE")
				: null;

		MeetingChatMessage saved = chatRepository.save(
				MeetingChatMessage.builder()
						.meeting(meeting)
						.user(me)
						.content(hasContent ? content : null)
						.attachmentUrl(attachmentUrl)
						.attachmentType(attachmentType)
						.attachmentName(hasAttachment ? trimToNull(request.attachmentName()) : null)
						.attachmentSize(hasAttachment ? request.attachmentSize() : null)
						.build());

		// 다른 멤버들에게 알림을 남긴다(보낸 사람·알림 끈 사용자 제외).
		notificationService.notifyChatMessage(meeting, me, saved);

		// 새 메시지에는 아직 리액션이 없다.
		MeetingChatMessageResponse response = MeetingChatMessageResponse.from(saved, me.getId(), List.of());
		// 커밋 이후 참여자들에게 브로드캐스트(수신자는 senderId로 mine을 재계산).
		eventPublisher.publishEvent(new ChatMessageCreatedEvent(meetingId, response));
		return response;
	}

	/**
	 * 내 메시지 삭제(soft-delete). 참여자이면서 보낸 사람만 가능하고, 시스템 메시지는 지울 수 없다.
	 * 커밋 이후 참여자들에게 삭제를 브로드캐스트해 화면에서 바로 사라지게 한다.
	 */
	@Transactional
	public void delete(Long meetingId, Long messageId) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getParticipatingMeeting(meetingId, me);

		MeetingChatMessage message = chatRepository.findById(messageId)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 메시지입니다. id=" + messageId));
		if (!message.getMeeting().getId().equals(meeting.getId())) {
			throw new IllegalArgumentException("해당 모임의 메시지가 아닙니다.");
		}
		if (message.isDeleted()) {
			return; // 이미 지워졌으면 그대로 성공 처리(연타·중복 요청)
		}
		if (!MeetingChatMessage.TYPE_TEXT.equals(message.getMessageType())) {
			throw new IllegalStateException("이 메시지는 삭제할 수 없어요.");
		}
		if (message.getUser() == null || !message.getUser().getId().equals(me.getId())) {
			throw new IllegalStateException("내가 보낸 메시지만 삭제할 수 있어요.");
		}

		message.softDelete();
		notificationService.deleteForMessage(messageId);
		eventPublisher.publishEvent(new ChatMessageDeletedEvent(meetingId, messageId));
	}

	/**
	 * 메시지에 이모지 리액션을 토글한다. 참여자만 가능.
	 * 같은 이모지를 다시 누르면 취소, 아니면 추가. 한 메시지에 여러 이모지를 동시에 달 수 있다.
	 */
	@Transactional
	public MeetingChatMessageResponse react(Long meetingId, Long messageId, MeetingChatReactRequest request) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getParticipatingMeeting(meetingId, me);

		String emoji = request.emoji() != null ? request.emoji().strip() : "";
		if (!ALLOWED_REACTIONS.contains(emoji)) {
			throw new IllegalArgumentException("사용할 수 없는 이모지입니다.");
		}

		MeetingChatMessage message = chatRepository.findById(messageId)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 메시지입니다. id=" + messageId));
		if (!message.getMeeting().getId().equals(meeting.getId())) {
			throw new IllegalArgumentException("해당 모임의 메시지가 아닙니다.");
		}

		Optional<MeetingChatReaction> existing = reactionRepository.findByMessageAndUserAndEmoji(message, me, emoji);
		if (existing.isPresent()) {
			reactionRepository.delete(existing.get()); // 같은 이모지 → 토글 취소
		} else {
			reactionRepository.save(
					MeetingChatReaction.builder()
							.message(message)
							.user(me)
							.emoji(emoji)
							.build());
		}

		List<MeetingChatReaction> reactions = reactionRepository.findByMessage(message);

		// 커밋 이후 참여자들에게 이모지별 userId 목록을 브로드캐스트(수신자가 count/mine 계산).
		List<ChatReactionChangedEvent.EmojiUserIds> composition = reactions.stream()
				.collect(Collectors.groupingBy(
						MeetingChatReaction::getEmoji,
						LinkedHashMap::new,
						Collectors.mapping(r -> r.getUser().getId(), Collectors.toList())))
				.entrySet().stream()
				.map(e -> new ChatReactionChangedEvent.EmojiUserIds(e.getKey(), e.getValue()))
				.toList();
		eventPublisher.publishEvent(new ChatReactionChangedEvent(meetingId, messageId, composition));

		return MeetingChatMessageResponse.from(message, me.getId(), reactions);
	}

	/**
	 * 최근 메시지 윈도우의 리액션 집계(폴링용). 전체 히스토리를 매번 긁지 않도록 최신 id 기준
	 * {@link #REACTION_POLL_WINDOW}개 범위만 조회한다. 윈도우 밖(오래된 메시지)의 리액션 변경은
	 * 재진입(전체 로드) 시 반영된다. fromMessageId를 함께 반환해 프런트가 갱신 범위를 알 수 있게 한다.
	 */
	public MeetingChatReactionsResponse getReactions(Long meetingId) {
		User me = currentUserResolver.getCurrentUser();
		Meeting meeting = getParticipatingMeeting(meetingId, me);

		Long maxId = chatRepository.findMaxIdByMeeting(meeting);
		long fromId = (maxId == null) ? 0L : Math.max(0L, maxId - REACTION_POLL_WINDOW);

		List<MeetingChatReaction> reactions = reactionRepository.findByMeetingFromMessageId(meeting, fromId);
		return MeetingChatReactionsResponse.of(fromId, reactions, me.getId());
	}

	/** 메시지 묶음의 리액션을 한 번에 조회해 messageId별로 묶는다(N+1 방지). */
	private Map<Long, List<MeetingChatReaction>> loadReactions(List<MeetingChatMessage> messages) {
		if (messages.isEmpty()) {
			return Map.of();
		}
		return reactionRepository.findByMessageIn(messages).stream()
				.collect(Collectors.groupingBy(r -> r.getMessage().getId()));
	}

	/** 공백만 있거나 빈 문자열이면 null, 아니면 trim한 값. */
	private static String trimToNull(String s) {
		if (s == null) {
			return null;
		}
		String t = s.strip();
		return t.isEmpty() ? null : t;
	}

	/** 참여 중인 모임만 반환. host도 생성 시 멤버로 등록되므로 멤버십 검사로 충분하다. */
	private Meeting getParticipatingMeeting(Long meetingId, User me) {
		Meeting meeting = meetingRepository.findById(meetingId)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 모임입니다. id=" + meetingId));
		if (!meetingMemberRepository.existsByMeetingAndUser(meeting, me)) {
			throw new IllegalStateException("참여 중인 모임에서만 대화할 수 있습니다.");
		}
		return meeting;
	}
}
