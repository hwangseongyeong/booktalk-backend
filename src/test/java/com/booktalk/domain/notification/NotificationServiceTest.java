package com.booktalk.domain.notification;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingMember;
import com.booktalk.domain.meeting.chat.MeetingChatMessage;
import com.booktalk.domain.user.User;
import com.booktalk.global.security.CurrentUserResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 모임 채팅 알림 — 보낸 사람·알림 끈 사용자는 빼고 멤버에게 스냅샷 알림을 남긴다. */
@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

	@Mock private com.booktalk.domain.block.UserBlockRepository userBlockRepository;
	@Mock private NotificationRepository notificationRepository;
	@Mock private CurrentUserResolver currentUserResolver;

	@InjectMocks
	private NotificationService notificationService;

	private User sender;
	private User member;
	private User muted;
	private Meeting meeting;

	@BeforeEach
	void setUp() {
		sender = user(1L, "바나나");
		member = user(2L, "사과");
		muted = user(3L, "포도");
		muted.changeNotificationEnabled(false);
		Book book = Book.builder().title("소년이 온다").build();
		meeting = Meeting.builder()
				.host(sender).book(book).name("한 장씩 읽는 모임")
				.readingMode(Meeting.ReadingMode.TOGETHER).capacity(6).build();
		ReflectionTestUtils.setField(meeting, "id", 10L);
		for (User u : List.of(sender, member, muted)) {
			meeting.addMember(MeetingMember.builder().meeting(meeting).user(u).build());
		}
	}

	@Test
	@DisplayName("보낸 사람을 차단한 멤버에게는 알림을 남기지 않는다")
	void skips_members_who_blocked_sender() {
		org.mockito.BDDMockito.given(userBlockRepository.findBlockerIds(1L)).willReturn(java.util.Set.of(2L));

		notificationService.notifyChatMessage(meeting, sender, message(5L, "안녕", null));

		verify(notificationRepository, never()).saveAll(anyList());
	}

	@Test
	@DisplayName("보낸 사람과 알림을 끈 멤버를 빼고 알림을 남긴다")
	@SuppressWarnings("unchecked")
	void notifies_other_members_only() {
		MeetingChatMessage msg = message(5L, "오늘 3장까지 읽었어요", null);

		notificationService.notifyChatMessage(meeting, sender, msg);

		ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
		verify(notificationRepository).saveAll(captor.capture());
		List<Notification> saved = captor.getValue();
		assertThat(saved).hasSize(1);
		Notification n = saved.get(0);
		assertThat(n.getUser()).isSameAs(member);
		assertThat(n.getMeetingId()).isEqualTo(10L);
		assertThat(n.getMessageId()).isEqualTo(5L);
		assertThat(n.getMeetingName()).isEqualTo("한 장씩 읽는 모임");
		assertThat(n.getActorNickname()).isEqualTo("바나나");
		assertThat(n.getContent()).isEqualTo("오늘 3장까지 읽었어요");
		assertThat(n.isRead()).isFalse();
	}

	@Test
	@DisplayName("사진만 보낸 메시지는 '사진을 보냈어요.'로 남긴다")
	void image_only_preview() {
		MeetingChatMessage msg = message(6L, null, "IMAGE");
		assertThat(NotificationService.previewOf(msg)).isEqualTo("사진을 보냈어요.");
	}

	@Test
	@DisplayName("받을 사람이 없으면 저장하지 않는다")
	void no_recipients() {
		Meeting solo = Meeting.builder()
				.host(sender).book(Book.builder().title("책").build()).name("혼자")
				.readingMode(Meeting.ReadingMode.TOGETHER).capacity(6).build();
		solo.addMember(MeetingMember.builder().meeting(solo).user(sender).build());

		notificationService.notifyChatMessage(solo, sender, message(7L, "안녕", null));

		verify(notificationRepository, never()).saveAll(anyList());
	}

	private MeetingChatMessage message(Long id, String content, String attachmentType) {
		MeetingChatMessage m = MeetingChatMessage.builder()
				.meeting(meeting).user(sender).content(content)
				.attachmentUrl(attachmentType != null ? "/api/v1/uploads/images/a.png" : null)
				.attachmentType(attachmentType)
				.build();
		ReflectionTestUtils.setField(m, "id", id);
		return m;
	}

	private static User user(Long id, String nickname) {
		User u = User.builder().nickname(nickname).oauthProvider("KAKAO").providerId("p" + id).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}
}
