package com.booktalk.domain.meeting.dto;

import jakarta.validation.constraints.Size;

/** 모임 이름·소개 수정(모임장). 보낸 값만 바꾼다. 소개를 빈 문자열로 보내면 지운다. */
public record MeetingUpdateRequest(
		@Size(min = 1, max = 255, message = "모임 이름은 1~255자예요.") String name,
		@Size(max = 500, message = "모임 소개는 500자까지 쓸 수 있어요.") String description
) {
}
