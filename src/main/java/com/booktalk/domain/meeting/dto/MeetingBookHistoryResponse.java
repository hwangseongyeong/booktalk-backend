package com.booktalk.domain.meeting.dto;

import com.booktalk.domain.book.dto.BookResponse;
import com.booktalk.domain.meeting.MeetingBook;

import java.time.LocalDateTime;

/** 함께 읽은 책 한 권. endedAt이 null이면 지금 읽는 책. */
public record MeetingBookHistoryResponse(
		BookResponse book,
		LocalDateTime startedAt,
		LocalDateTime endedAt
) {
	public static MeetingBookHistoryResponse from(MeetingBook mb) {
		return new MeetingBookHistoryResponse(BookResponse.from(mb.getBook()), mb.getStartedAt(), mb.getEndedAt());
	}
}
