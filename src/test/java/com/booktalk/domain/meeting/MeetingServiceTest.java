package com.booktalk.domain.meeting;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.meeting.chat.MeetingChatMessage;
import com.booktalk.domain.meeting.chat.MeetingChatMessageRepository;
import com.booktalk.domain.meeting.dto.MeetingDetailResponse;
import com.booktalk.domain.meeting.dto.MeetingResponse;
import org.springframework.context.ApplicationEventPublisher;
import com.booktalk.domain.user.User;
import com.booktalk.global.security.CurrentUserResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

/**
 * 역할 구분 없는 모임의 권한 시나리오 검증.
 * 생성자(host)만 종료/시작할 수 있고, host는 모임을 나갈 수 없다(종료해야 함).
 * MySQL 전용 프로젝트라 DB 없이 돌릴 수 있도록 서비스 계층을 Mockito로 단위 테스트한다.
 */
@ExtendWith(MockitoExtension.class)
class MeetingServiceTest {

	@Mock
	private MeetingRepository meetingRepository;
	@Mock
	private MeetingMemberRepository meetingMemberRepository;
	@Mock
	private BookRepository bookRepository;
	@Mock
	private CurrentUserResolver currentUserResolver;
	@Mock
	private MeetingBookRepository meetingBookRepository;
	@Mock
	private MeetingChatMessageRepository chatRepository;
	@Mock
	private ApplicationEventPublisher eventPublisher;

	@InjectMocks
	private MeetingService meetingService;

	private User host;
	private User member;
	private Meeting meeting;
	private MeetingMember hostMember;
	private MeetingMember normalMember;

	@BeforeEach
	void setUp() {
		host = userWithId(1L, "생성자");
		member = userWithId(2L, "멤버");

		Book book = Book.builder().title("테스트 책").build();
		meeting = Meeting.builder()
				.host(host)
				.book(book)
				.name("테스트 모임")
				.readingMode(Meeting.ReadingMode.TOGETHER)
				.capacity(6)
				.build();

		hostMember = MeetingMember.builder().meeting(meeting).user(host).build();
		normalMember = MeetingMember.builder().meeting(meeting).user(member).build();
		meeting.addMember(hostMember);
		meeting.addMember(normalMember);
	}

	@Test
	@DisplayName("모임장이 나가면 모임이 끝난다")
	void host_leave_closes_meeting() {
		given(currentUserResolver.getCurrentUser()).willReturn(host);
		given(meetingRepository.findById(10L)).willReturn(Optional.of(meeting));
		stubChatSave();

		meetingService.leave(10L);

		assertThat(meeting.getStatus()).isEqualTo(Meeting.MeetingStatus.CLOSED);
		assertThat(meeting.getMembers()).contains(hostMember);
	}

	@Test
	@DisplayName("모임장은 다른 멤버에게 모임장을 넘길 수 있고, 채팅에 기록이 남는다")
	void host_transfers_host() {
		given(currentUserResolver.getCurrentUser()).willReturn(host);
		given(meetingRepository.findByIdForUpdate(10L)).willReturn(Optional.of(meeting));
		stubChatSave();

		MeetingDetailResponse res = meetingService.transferHost(10L, 2L);

		assertThat(meeting.isHostedBy(member)).isTrue();
		assertThat(res.isHost()).isFalse();
		assertThat(res.hostId()).isEqualTo(2L);
		verify(chatRepository).save(any(MeetingChatMessage.class));
	}

	@Test
	@DisplayName("모임장이 아니면 모임장을 넘길 수 없다")
	void member_cannot_transfer_host() {
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingRepository.findByIdForUpdate(10L)).willReturn(Optional.of(meeting));

		assertThatThrownBy(() -> meetingService.transferHost(10L, 2L))
				.isInstanceOf(IllegalStateException.class);
	}

	@Test
	@DisplayName("멤버가 아닌 사람에게는 모임장을 넘길 수 없다")
	void cannot_transfer_to_non_member() {
		given(currentUserResolver.getCurrentUser()).willReturn(host);
		given(meetingRepository.findByIdForUpdate(10L)).willReturn(Optional.of(meeting));

		assertThatThrownBy(() -> meetingService.transferHost(10L, 99L))
				.isInstanceOf(IllegalArgumentException.class);
	}

	private void stubChatSave() {
		given(chatRepository.save(any(MeetingChatMessage.class))).willAnswer(inv -> {
			MeetingChatMessage m = inv.getArgument(0);
			ReflectionTestUtils.setField(m, "id", 1L);
			return m;
		});
	}

	@Test
	@DisplayName("일반 멤버는 모임을 나갈 수 있다")
	void member_can_leave() {
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingRepository.findById(10L)).willReturn(Optional.of(meeting));
		given(meetingMemberRepository.findByMeetingAndUser(meeting, member))
				.willReturn(Optional.of(normalMember));

		meetingService.leave(10L);

		assertThat(meeting.getMembers()).doesNotContain(normalMember);
		assertThat(meeting.getMembers()).contains(hostMember);
		assertThat(meeting.getCurrentMemberCount()).isEqualTo(1);
		verify(meetingMemberRepository).delete(normalMember);
	}

	@Test
	@DisplayName("생성자만 모임을 종료할 수 있다")
	void only_host_can_close() {
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingRepository.findByIdForUpdate(10L)).willReturn(Optional.of(meeting));

		assertThatThrownBy(() -> meetingService.close(10L))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("생성자만 모임을 종료할 수 있습니다");
	}

	@Test
	@DisplayName("생성자는 모임을 종료할 수 있다")
	void host_can_close() {
		given(currentUserResolver.getCurrentUser()).willReturn(host);
		given(meetingRepository.findByIdForUpdate(10L)).willReturn(Optional.of(meeting));
		stubChatSave();

		MeetingResponse closed = meetingService.close(10L);

		assertThat(meeting.getStatus()).isEqualTo(Meeting.MeetingStatus.CLOSED);
		assertThat(closed.status()).isEqualTo("CLOSED");
		assertThat(closed.isHost()).isTrue();
		assertThat(closed.joined()).isTrue();
	}

	@Test
	@DisplayName("유효한 초대 토큰으로 모임에 참여할 수 있다")
	void join_by_invite_token() {
		User invitee = userWithId(3L, "초대받은사람");
		given(currentUserResolver.getCurrentUser()).willReturn(invitee);
		given(meetingRepository.findByInviteToken("tok")).willReturn(Optional.of(meeting));
		given(meetingMemberRepository.existsByMeetingAndUser(meeting, invitee)).willReturn(false);

		meetingService.joinByInviteToken("tok");

		assertThat(meeting.getMembers()).anyMatch(m -> m.getUser().getId().equals(3L));
		verify(meetingMemberRepository).save(any(MeetingMember.class));
	}

	@Test
	@DisplayName("유효하지 않은 초대 토큰은 참여에 실패한다")
	void join_by_invalid_token() {
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingRepository.findByInviteToken("bad")).willReturn(Optional.empty());

		assertThatThrownBy(() -> meetingService.joinByInviteToken("bad"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("유효하지 않은 초대 링크");
	}

	@Test
	@DisplayName("공개 모임은 초대 없이 직접 참여할 수 있다")
	void join_public_meeting_directly() {
		User invitee = userWithId(3L, "참여자");
		given(currentUserResolver.getCurrentUser()).willReturn(invitee);
		given(meetingRepository.findById(10L)).willReturn(Optional.of(meeting)); // setUp 모임은 기본 PUBLIC
		given(meetingMemberRepository.existsByMeetingAndUser(meeting, invitee)).willReturn(false);

		meetingService.join(10L);

		assertThat(meeting.getMembers()).anyMatch(m -> m.getUser().getId().equals(3L));
		verify(meetingMemberRepository).save(any(MeetingMember.class));
	}

	@Test
	@DisplayName("비공개 모임은 직접 참여할 수 없다(초대 링크 필요)")
	void cannot_join_private_meeting_directly() {
		Meeting privateMeeting = Meeting.builder()
				.host(host)
				.book(Book.builder().title("비공개 책").build())
				.name("비공개 모임")
				.readingMode(Meeting.ReadingMode.SOLO)
				.visibility(Meeting.Visibility.PRIVATE)
				.capacity(6)
				.build();
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingRepository.findById(20L)).willReturn(Optional.of(privateMeeting));

		assertThatThrownBy(() -> meetingService.join(20L))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("초대 링크로만");
	}

	@Test
	@DisplayName("생성자는 모임을 비공개로 전환할 수 있다")
	void host_can_change_visibility_to_private() {
		given(currentUserResolver.getCurrentUser()).willReturn(host);
		given(meetingRepository.findById(10L)).willReturn(Optional.of(meeting));

		meetingService.changeVisibility(10L, "PRIVATE");

		assertThat(meeting.isPublic()).isFalse();
	}

	@Test
	@DisplayName("생성자가 아니면 공개 범위를 변경할 수 없다")
	void non_host_cannot_change_visibility() {
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingRepository.findById(10L)).willReturn(Optional.of(meeting));

		assertThatThrownBy(() -> meetingService.changeVisibility(10L, "PRIVATE"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("생성자만 공개 범위를 변경");
	}

	private User userWithId(Long id, String nickname) {
		User user = User.builder()
				.nickname(nickname)
				.oauthProvider("KAKAO")
				.providerId("p" + id)
				.build();
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}
}
