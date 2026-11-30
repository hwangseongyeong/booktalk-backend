package com.booktalk.domain.feedback.dto;

import com.booktalk.domain.feedback.Feedback;

import java.time.LocalDateTime;

/** 어드민 피드백 목록 항목. 작성자는 닉네임만 보여 준다(탈퇴 시 '탈퇴한 사용자'). */
public record AdminFeedbackItem(Long id, Long userId, String nickname, String content, LocalDateTime createdAt) {
    public static AdminFeedbackItem from(Feedback f) {
        return new AdminFeedbackItem(f.getId(), f.getUser().getId(), f.getUser().getNickname(), f.getContent(), f.getCreatedAt());
    }
}
