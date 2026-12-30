package com.booktalk.domain.meeting.chat;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingBookRepository;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.meeting.MeetingRepository;
import com.booktalk.domain.meeting.chat.realtime.ChatMessageDeletedEvent;
import com.booktalk.domain.user.User;
import com.booktalk.global.security.CurrentUserResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 채팅 내 메시지 삭제 — 보낸 사람만, 시스템 메시지 불가, soft-delete + 삭제 브로드캐스트. */
@ExtendWith(MockitoExtension.class)
class MeetingChatDeleteTest {

	@Mock private com.booktalk.domain.block.UserBlockRepository userBlockRepository;
	@Mock private MeetingRepository meetingRepository;
	@Mock private MeetingMemberRepository meetingMemberRepository;
	@Mock private MeetingChatMessageRepository chatRepository;
	@Mock private MeetingChatReactionRepository reactionRepository;
	@Mock private BookRepository bookRepository;
	@Mock private MeetingBookRepository meetingBookRepository;
	@Mock private CurrentUserResolver currentUserResolver;
	@Mock private ApplicationEventPublisher eventPublisher;
	@Mock private com.booktalk.domain.notification.NotificationService notificationService;

	@InjectMocks
	private MeetingChatService chatService;

	private User writer;
	private User other;
	private Meeting meeting;

	@BeforeEach
	void setUp() {
		writer = user(1L, "바나나");
		other = user(2L, "사과");
		Book book = Book.builder().title("소년이 온다").build();
		ReflectionTestUtils.setField(book, "id", 100L);
		meeting = Meeting.builder()
				.host(writer).book(book).name("모임")
				.readingMode(Meeting.ReadingMode.TOGETHER).capacity(6).build();
		ReflectionTestUtils.setField(meeting, "id", 10L);
		lenient().when(meetingRepository.findById(10L)).thenReturn(Optional.of(meeting));
		lenient().when(meetingMemberRepository.existsByMeetingAndUser(any(), any())).thenReturn(true);
	}

	@Test
	@DisplayName("보낸 사람은 자기 메시지를 지울 수 있고, 삭제가 브로드캐스트된다")
	void writer_deletes_own_message() {
		MeetingChatMessage msg = text(5L, writer);
		given(currentUserResolver.getCurrentUser()).willReturn(writer);
		given(chatRepository.findById(5L)).willReturn(Optional.of(msg));

		chatService.delete(10L, 5L);

		assertThat(msg.isDeleted()).isTrue();
		verify(eventPublisher).publishEvent(new ChatMessageDeletedEvent(10L, 5L));
	}

	@Test
	@DisplayName("다른 사람 메시지는 지울 수 없다")
	void cannot_delete_others_message() {
		MeetingChatMessage msg = text(5L, writer);
		given(currentUserResolver.getCurrentUser()).willReturn(other);
		given(chatRepository.findById(5L)).willReturn(Optional.of(msg));

		assertThatThrownBy(() -> chatService.delete(10L, 5L))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("내가 보낸 메시지만");
		assertThat(msg.isDeleted()).isFalse();
		verify(eventPublisher, never()).publishEvent(any());
	}

	@Test
	@DisplayName("시스템 메시지(다음 책 정함 등)는 지울 수 없다")
	void cannot_delete_system_message() {
		MeetingChatMessage msg = MeetingChatMessage.bookChange(meeting, writer, "이전 책", "다음 책");
		ReflectionTestUtils.setField(msg, "id", 6L);
		given(currentUserResolver.getCurrentUser()).willReturn(writer);
		given(chatRepository.findById(6L)).willReturn(Optional.of(msg));

		assertThatThrownBy(() -> chatService.delete(10L, 6L))
				.isInstanceOf(IllegalStateException.class);
		assertThat(msg.isDeleted()).isFalse();
	}

	@Test
	@DisplayName("이미 지운 메시지를 다시 지우면 아무 일 없이 성공한다")
	void delete_is_idempotent() {
		MeetingChatMessage msg = text(5L, writer);
		msg.softDelete();
		given(currentUserResolver.getCurrentUser()).willReturn(writer);
		given(chatRepository.findById(5L)).willReturn(Optional.of(msg));

		chatService.delete(10L, 5L);

		verify(eventPublisher, never()).publishEvent(any());
	}

	private MeetingChatMessage text(Long id, User sender) {
		MeetingChatMessage m = MeetingChatMessage.builder()
				.meeting(meeting).user(sender).content("안녕하세요").build();
		ReflectionTestUtils.setField(m, "id", id);
		return m;
	}

	private static User user(Long id, String nickname) {
		User u = User.builder().nickname(nickname).oauthProvider("KAKAO").providerId("p" + id).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}
}
