package com.booktalk.domain.meeting.dto;

import jakarta.validation.constraints.NotNull;

/** 모임장 넘기기 요청. userId: 새 모임장(이 모임의 멤버). */
public record MeetingHostTransferRequest(
		@NotNull(message = "새 모임장을 골라주세요.") Long userId
) {
}
