package com.booktalk.domain.user;

import com.booktalk.domain.block.UserBlockRepository;
import com.booktalk.domain.booknote.BookNote;
import com.booktalk.domain.booknote.BookNoteRepository;
import com.booktalk.domain.feedback.FeedbackRepository;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingMember;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.meeting.MeetingService;
import com.booktalk.domain.notification.NotificationRepository;
import com.booktalk.domain.readingrecord.ReadingRecordRepository;
import com.booktalk.domain.upload.UploadService;
import com.booktalk.domain.user.dto.UserProfileResponse;
import com.booktalk.domain.user.dto.UserSettingsRequest;
import com.booktalk.domain.user.dto.UserUpdateRequest;
import com.booktalk.global.common.ObjectionableTextFilter;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final CurrentUserResolver currentUserResolver;
    private final ReadingRecordRepository readingRecordRepository;
    private final MeetingMemberRepository meetingMemberRepository;
    private final MeetingService meetingService;
    private final BookNoteRepository bookNoteRepository;
    private final FeedbackRepository feedbackRepository;
    private final NotificationRepository notificationRepository;
    private final UploadService uploadService;
    private final UserBlockRepository userBlockRepository;

    public UserProfileResponse getMyProfile() {
        return UserProfileResponse.from(currentUserResolver.getCurrentUser());
    }

    /** 닉네임/프로필 수정. 온보딩 1~2단계에서도 이 API로 저장한다. */
    @Transactional
    public UserProfileResponse updateMyProfile(UserUpdateRequest request) {
        User user = currentUserResolver.getCurrentUser();
        ObjectionableTextFilter.check(request.nickname());
        user.editProfile(request.nickname(), request.profileImageUrl(), request.profileColor());
        return UserProfileResponse.from(user);
    }

    /** 온보딩(닉네임 → 프로필 → 친구초대) 완료 표시. 이후 로그인은 소셜 프로필로 덮어쓰지 않는다. */
    @Transactional
    public UserProfileResponse completeOnboarding() {
        User user = currentUserResolver.getCurrentUser();
        user.completeOnboarding();
        return UserProfileResponse.from(user);
    }

    /** 내정보 설정 변경(알림 켬/끔). */
    @Transactional
    public UserProfileResponse updateMySettings(UserSettingsRequest request) {
        User user = currentUserResolver.getCurrentUser();
        user.changeNotificationEnabled(request.notificationEnabled());
        return UserProfileResponse.from(user);
    }

    /**
     * 회원탈퇴.
     * - 개인 기록(담아둔 책·독서중·완독), 혼자 북톡 글, 피드백, 받은 알림, 차단 목록은 삭제한다.
     * - 혼자 북톡 사진과 직접 올린 프로필 사진 파일도 커밋 뒤 저장소에서 지운다(외부 소셜 프로필 URL은 건너뜀).
     * - 함께 북톡(모임 채팅) 메시지는 다른 사람과 나눈 대화라 남기고, 작성자를 '탈퇴한 사용자'로 익명화한다.
     * - 내가 만든 모임은 종료하고, 참여 중인 모임에서는 나간다.
     */
    @Transactional
    public void withdraw() {
        User user = currentUserResolver.getCurrentUser();

        readingRecordRepository.deleteByUser(user);

        List<String> imageUrls = new ArrayList<>();
        List<BookNote> notes = bookNoteRepository.findByUser(user);
        notes.forEach(n -> imageUrls.add(n.getImageUrl()));
        bookNoteRepository.deleteAll(notes);
        feedbackRepository.deleteByUser(user);
        notificationRepository.deleteByUser(user);
        userBlockRepository.deleteByUser(user);
        imageUrls.add(user.getProfileImageUrl());

        for (MeetingMember member : meetingMemberRepository.findByUserOrderByMeetingIdDesc(user)) {
            Meeting meeting = member.getMeeting();
            if (meeting.isHostedBy(user)) {
                // 모임 끝내기와 같은 경로: 읽던 책 이력 종료 + 채팅에 '모임을 끝냈어요' (이미 끝났으면 아무것도 안 함)
                meetingService.closeWithMessage(meeting, user);
            } else {
                meeting.getMembers().remove(member);
                meetingMemberRepository.delete(member);
            }
        }

        user.withdraw();
        uploadService.deleteImagesAfterCommit(imageUrls);
    }
}
