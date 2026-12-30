package com.booktalk.domain.meeting.chat;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingBookRepository;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.meeting.MeetingRepository;
import com.booktalk.domain.meeting.chat.dto.MeetingChatMessageResponse;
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

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;

/** 차단한 사용자의 메시지는 목록에서 빠지고, 시스템 메시지는 남는다. */
@ExtendWith(MockitoExtension.class)
class MeetingChatBlockTest {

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
	@DisplayName("내가 차단한 사람의 메시지는 빼고, 그 사람이 남긴 시스템 메시지는 보인다")
	void hides_blocked_users_messages() {
		MeetingChatMessage fromBlocked = text(5L, writer);
		MeetingChatMessage mine = text(6L, other);
		MeetingChatMessage system = MeetingChatMessage.bookChange(meeting, writer, "이전 책", "다음 책");
		ReflectionTestUtils.setField(system, "id", 7L);
		given(currentUserResolver.getCurrentUser()).willReturn(other);
		given(chatRepository.findByMeetingAndDeletedFalseOrderByIdAsc(meeting)).willReturn(List.of(fromBlocked, mine, system));
		given(userBlockRepository.findBlockedIds(2L)).willReturn(Set.of(1L));

		assertThat(chatService.getMessages(10L, null)).extracting(MeetingChatMessageResponse::id).containsExactly(6L, 7L);
	}

	@Test
	@DisplayName("금칙어가 든 메시지는 저장하지 않는다")
	void rejects_objectionable_message() {
		given(currentUserResolver.getCurrentUser()).willReturn(other);

		org.assertj.core.api.Assertions.assertThatThrownBy(() -> chatService.send(10L,
						new com.booktalk.domain.meeting.chat.dto.MeetingChatSendRequest("병신", null, null, null, null)))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("부적절한 표현");
		org.mockito.Mockito.verify(chatRepository, org.mockito.Mockito.never()).save(any());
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
