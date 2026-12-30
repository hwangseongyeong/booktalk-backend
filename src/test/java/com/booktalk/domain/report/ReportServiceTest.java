package com.booktalk.domain.report;

import com.booktalk.domain.admin.AdminAuditService;
import com.booktalk.domain.book.Book;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.meeting.chat.MeetingChatMessage;
import com.booktalk.domain.meeting.chat.MeetingChatMessageRepository;
import com.booktalk.domain.report.dto.ReportCreateRequest;
import com.booktalk.domain.user.User;
import com.booktalk.domain.user.UserRepository;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 신고 — 참여 중인 모임의 남의 메시지만, 중복은 한 번만, 내용은 스냅샷으로 남긴다. */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

	@Mock private ReportRepository reportRepository;
	@Mock private MeetingChatMessageRepository chatMessageRepository;
	@Mock private MeetingMemberRepository meetingMemberRepository;
	@Mock private UserRepository userRepository;
	@Mock private CurrentUserResolver currentUserResolver;
	@Mock private AdminAuditService adminAuditService;
	@InjectMocks private ReportService reportService;

	private User me;
	private User other;
	private MeetingChatMessage message;

	@BeforeEach
	void setUp() {
		me = user(1L);
		other = user(2L);
		Meeting meeting = Meeting.builder().host(other).book(Book.builder().title("책").build()).name("모임")
				.readingMode(Meeting.ReadingMode.TOGETHER).capacity(6).build();
		ReflectionTestUtils.setField(meeting, "id", 10L);
		message = MeetingChatMessage.builder().meeting(meeting).user(other).content("나쁜 말").build();
		ReflectionTestUtils.setField(message, "id", 5L);
		given(currentUserResolver.getCurrentUser()).willReturn(me);
		lenient().when(chatMessageRepository.findById(5L)).thenReturn(Optional.of(message));
		lenient().when(meetingMemberRepository.existsByMeetingAndUser(meeting, me)).thenReturn(true);
	}

	@Test
	@DisplayName("메시지를 신고하면 작성자와 내용 스냅샷이 남는다")
	void reports_message_with_snapshot() {
		reportService.create(new ReportCreateRequest(5L, null, ReportReason.ABUSE, "  "));

		ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
		verify(reportRepository).save(captor.capture());
		Report r = captor.getValue();
		assertThat(r.getTargetUser()).isSameAs(other);
		assertThat(r.getMeetingId()).isEqualTo(10L);
		assertThat(r.getContentSnapshot()).isEqualTo("나쁜 말");
		assertThat(r.getDetail()).isNull();
	}

	@Test
	@DisplayName("같은 메시지를 다시 신고하면 새로 쌓지 않는다")
	void ignores_duplicate() {
		given(reportRepository.existsByReporterAndMessageId(me, 5L)).willReturn(true);
		reportService.create(new ReportCreateRequest(5L, null, ReportReason.ABUSE, null));
		verify(reportRepository, never()).save(any());
	}

	@Test
	@DisplayName("참여하지 않은 모임의 메시지는 신고할 수 없다")
	void rejects_non_member() {
		given(meetingMemberRepository.existsByMeetingAndUser(message.getMeeting(), me)).willReturn(false);
		assertThatThrownBy(() -> reportService.create(new ReportCreateRequest(5L, null, ReportReason.SPAM, null)))
				.isInstanceOf(IllegalStateException.class);
		verify(reportRepository, never()).save(any());
	}

	@Test
	@DisplayName("나 자신은 신고할 수 없다")
	void rejects_self() {
		given(userRepository.findById(1L)).willReturn(Optional.of(me));
		assertThatThrownBy(() -> reportService.create(new ReportCreateRequest(null, 1L, ReportReason.SPAM, null)))
				.isInstanceOf(IllegalArgumentException.class);
	}

	private static User user(Long id) {
		User u = User.builder().nickname("u" + id).oauthProvider("KAKAO").providerId("p" + id).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}
}
