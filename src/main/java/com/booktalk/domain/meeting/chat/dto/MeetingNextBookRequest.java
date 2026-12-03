package com.booktalk.domain.meeting.chat.dto;

import jakarta.validation.constraints.NotNull;

/** 함께 북톡 '다음 책 정하기' 요청(모임장). 카카오 검색 결과는 프런트가 먼저 책을 등록한 뒤 id를 보낸다. */
public record MeetingNextBookRequest(
		@NotNull(message = "bookId는 필수입니다.") Long bookId
) {
}
