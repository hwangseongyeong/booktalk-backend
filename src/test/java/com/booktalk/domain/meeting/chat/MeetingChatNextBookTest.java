package com.booktalk.domain.meeting.chat;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.meeting.MeetingRepository;
import com.booktalk.domain.meeting.chat.dto.MeetingChatMessageResponse;
import com.booktalk.domain.meeting.chat.dto.MeetingNextBookRequest;
import com.booktalk.domain.meeting.chat.realtime.ChatMessageCreatedEvent;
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

/** 함께 북톡 '다음 책 정하기' — 모임장만, 책 교체 + 시스템 메시지 저장·브로드캐스트. */
@ExtendWith(MockitoExtension.class)
class MeetingChatNextBookTest {

	@Mock private com.booktalk.domain.block.UserBlockRepository userBlockRepository;
	@Mock private MeetingRepository meetingRepository;
	@Mock private MeetingMemberRepository meetingMemberRepository;
	@Mock private MeetingChatMessageRepository chatRepository;
	@Mock private MeetingChatReactionRepository reactionRepository;
	@Mock private BookRepository bookRepository;
	@Mock private com.booktalk.domain.meeting.MeetingBookRepository meetingBookRepository;
	@Mock private CurrentUserResolver currentUserResolver;
	@Mock private ApplicationEventPublisher eventPublisher;
	@Mock private com.booktalk.domain.notification.NotificationService notificationService;

	@InjectMocks
	private MeetingChatService chatService;

	private User host;
	private User member;
	private Meeting meeting;
	private Book current;
	private Book next;

	@BeforeEach
	void setUp() {
		host = user(1L, "바나나");
		member = user(2L, "사과");
		current = book(100L, "소년이 온다");
		next = book(200L, "여덟 단어");
		meeting = Meeting.builder()
				.host(host).book(current).name("한 장씩 읽고 문장을 나눠요")
				.readingMode(Meeting.ReadingMode.TOGETHER).capacity(6).build();
		lenient().when(meetingRepository.findById(10L)).thenReturn(Optional.of(meeting));
		lenient().when(meetingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(meeting));
	}

	@Test
	@DisplayName("모임장은 다음 책을 정할 수 있고, 채팅에 시스템 메시지가 남는다")
	void host_changes_book() {
		given(currentUserResolver.getCurrentUser()).willReturn(host);
		given(meetingMemberRepository.existsByMeetingAndUser(meeting, host)).willReturn(true);
		given(bookRepository.findById(200L)).willReturn(Optional.of(next));
		given(chatRepository.save(any(MeetingChatMessage.class))).willAnswer(inv -> {
			MeetingChatMessage m = inv.getArgument(0);
			ReflectionTestUtils.setField(m, "id", 5L);
			return m;
		});

		MeetingChatMessageResponse res = chatService.changeBook(10L, new MeetingNextBookRequest(200L));

		assertThat(meeting.getBook()).isSameAs(next);
		assertThat(res.type()).isEqualTo("BOOK_CHANGE");
		assertThat(res.prevBookTitle()).isEqualTo("소년이 온다");
		assertThat(res.nextBookTitle()).isEqualTo("여덟 단어");
		assertThat(res.content()).contains("바나나님이 다음 책을 『여덟 단어』");
		verify(eventPublisher).publishEvent(any(ChatMessageCreatedEvent.class));
	}

	@Test
	@DisplayName("끝난 모임에는 글을 올릴 수 없다")
	void closed_meeting_rejects_message() {
		meeting.close();
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingMemberRepository.existsByMeetingAndUser(meeting, member)).willReturn(true);

		assertThatThrownBy(() -> chatService.send(10L,
				new com.booktalk.domain.meeting.chat.dto.MeetingChatSendRequest("안녕", null, null, null, null)))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("끝난 모임");
	}

	@Test
	@DisplayName("모임장이 아니면 다음 책을 정할 수 없다")
	void member_cannot_change_book() {
		given(currentUserResolver.getCurrentUser()).willReturn(member);
		given(meetingMemberRepository.existsByMeetingAndUser(meeting, member)).willReturn(true);

		assertThatThrownBy(() -> chatService.changeBook(10L, new MeetingNextBookRequest(200L)))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("모임장만");
		assertThat(meeting.getBook()).isSameAs(current);
		verify(chatRepository, never()).save(any());
	}

	@Test
	@DisplayName("지금 읽는 책을 다시 고르면 거절한다")
	void same_book_rejected() {
		given(currentUserResolver.getCurrentUser()).willReturn(host);
		given(meetingMemberRepository.existsByMeetingAndUser(meeting, host)).willReturn(true);
		given(bookRepository.findById(100L)).willReturn(Optional.of(current));

		assertThatThrownBy(() -> chatService.changeBook(10L, new MeetingNextBookRequest(100L)))
				.isInstanceOf(IllegalArgumentException.class);
	}

	private static User user(Long id, String nickname) {
		User u = User.builder().nickname(nickname).oauthProvider("KAKAO").providerId("p" + id).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private static Book book(Long id, String title) {
		Book b = Book.builder().title(title).build();
		ReflectionTestUtils.setField(b, "id", id);
		return b;
	}
}
