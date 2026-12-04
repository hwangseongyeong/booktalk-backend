package com.booktalk.domain.user;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingMember;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.readingrecord.ReadingRecordRepository;
import com.booktalk.global.security.CurrentUserResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 회원탈퇴: 개인 기록 삭제, 모임 처리(내가 만든 모임 종료 / 참여 모임 나가기), 계정 익명화. */
@ExtendWith(MockitoExtension.class)
class UserServiceWithdrawTest {

	@Mock private CurrentUserResolver currentUserResolver;
	@Mock private ReadingRecordRepository readingRecordRepository;
	@Mock private MeetingMemberRepository meetingMemberRepository;
	@Mock private com.booktalk.domain.meeting.MeetingService meetingService;
	@InjectMocks private UserService userService;

	private User user(Long id, String nickname) {
		User u = User.builder().nickname(nickname).email(nickname + "@example.com")
				.profileImageUrl("https://img/" + id).oauthProvider("KAKAO").providerId("p" + id).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private Meeting meeting(User host) {
		return Meeting.builder().host(host).book(Book.builder().title("책").build()).name("모임")
				.readingMode(Meeting.ReadingMode.TOGETHER).capacity(6).build();
	}

	@Test
	@DisplayName("탈퇴하면 기록을 지우고, 내가 만든 모임은 종료하고, 남의 모임에서는 나가며, 계정은 익명화한다")
	void withdraw() {
		User me = user(1L, "나");
		User other = user(2L, "남");

		Meeting mine = meeting(me);
		MeetingMember mineMember = MeetingMember.builder().meeting(mine).user(me).build();
		mine.addMember(mineMember);

		Meeting others = meeting(other);
		MeetingMember othersMember = MeetingMember.builder().meeting(others).user(me).build();
		others.addMember(othersMember);

		given(currentUserResolver.getCurrentUser()).willReturn(me);
		given(meetingMemberRepository.findByUserOrderByMeetingIdDesc(me)).willReturn(List.of(mineMember, othersMember));

		userService.withdraw();

		verify(readingRecordRepository).deleteByUser(me);
		verify(meetingService).closeWithMessage(mine, me); // 모임장인 모임은 끝내기 경로로 종료
		verify(meetingMemberRepository, never()).delete(mineMember);
		verify(meetingMemberRepository).delete(othersMember);
		assertThat(others.getMembers()).doesNotContain(othersMember);
		assertThat(others.getStatus()).isNotEqualTo(Meeting.MeetingStatus.CLOSED);

		assertThat(me.isWithdrawn()).isTrue();
		assertThat(me.getNickname()).isEqualTo("탈퇴한 사용자");
		assertThat(me.getEmail()).isNull();
		assertThat(me.getProfileImageUrl()).isNull();
		assertThat(me.getProviderId()).isEqualTo("withdrawn-1");
	}
}
