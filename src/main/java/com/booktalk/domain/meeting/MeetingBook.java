package com.booktalk.domain.meeting;

import com.booktalk.domain.book.Book;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 모임이 함께 읽은(읽는) 책 이력. endedAt이 null이면 지금 읽는 책. */
@Entity
@Table(name = "meeting_books")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingBook {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "meeting_id", nullable = false)
	private Meeting meeting;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "book_id", nullable = false)
	private Book book;

	@Column(nullable = false)
	private LocalDateTime startedAt;

	private LocalDateTime endedAt;

	public static MeetingBook start(Meeting meeting, Book book) {
		MeetingBook mb = new MeetingBook();
		mb.meeting = meeting;
		mb.book = book;
		mb.startedAt = LocalDateTime.now();
		return mb;
	}

	public void end() {
		if (this.endedAt == null) {
			this.endedAt = LocalDateTime.now();
		}
	}
}
