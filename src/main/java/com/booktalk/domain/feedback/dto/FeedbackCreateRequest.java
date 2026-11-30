package com.booktalk.domain.feedback.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FeedbackCreateRequest(
        @NotBlank(message = "내용을 입력해주세요.")
        @Size(max = 2000, message = "2000자 이내로 입력해주세요.")
        String content
) {
}
