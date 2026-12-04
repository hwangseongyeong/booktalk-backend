package com.booktalk.domain.readingrecord;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.user.User;
import com.booktalk.global.common.StringListConverter;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reading_records")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReadingRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "book_id", nullable = false)
	private Book book;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ReadingStatus status; // READING, COMPLETED

	private LocalDate startDate;

	private LocalDate endDate;

	private Double rating; // 0.0 ~ 5.0

	@Column(length = 500)
	private String oneLineNote;

	// 완독 시 선택한 '나의 단어' — 감정/분위기/장르에서 각각 최대 3개. 콤마 구분 문자열로 저장.
	@Convert(converter = StringListConverter.class)
	@Column(length = 255)
	private List<String> emotions = new ArrayList<>();   // 감정 (예: 따뜻한, 벅찬)

	@Convert(converter = StringListConverter.class)
	@Column(length = 255)
	private List<String> moods = new ArrayList<>();      // 분위기 (예: 매혹적인)

	@Convert(converter = StringListConverter.class)
	@Column(length = 255)
	private List<String> genres = new ArrayList<>();     // 장르 (예: 시)

	// 완독량. ALL(전체 읽었어요) / PARTIAL(일부 읽었어요)
	@Column(name = "read_amount", length = 20)
	private String readAmount;

	// 나의 단어(감정+분위기+장르)를 평면 목록으로도 보관한다. 서재/홈/북박스 표시에 재사용.
	@Convert(converter = StringListConverter.class)
	@Column(name = "my_words", length = 255)
	private List<String> myWords = new ArrayList<>();

	@Builder
	public ReadingRecord(User user, Book book, ReadingStatus status, LocalDate startDate) {
		this.user = user;
		this.book = book;
		this.status = status;
		this.startDate = startDate;
	}

	/** 읽고 싶은 책(WISHLIST) → 읽는 중(READING)으로 전환. */
	public void startReading(LocalDate startDate) {
		this.status = ReadingStatus.READING;
		this.startDate = startDate;
	}

	public void completeReading(LocalDate endDate, Double rating, String oneLineNote,
			List<String> emotions, List<String> moods, List<String> genres, String readAmount) {
		this.status = ReadingStatus.COMPLETED;
		this.endDate = endDate;
		this.rating = rating;
		this.oneLineNote = oneLineNote;
		this.emotions = (emotions != null) ? emotions : new ArrayList<>();
		this.moods = (moods != null) ? moods : new ArrayList<>();
		this.genres = (genres != null) ? genres : new ArrayList<>();
		this.readAmount = readAmount;

		List<String> words = new ArrayList<>();
		words.addAll(this.emotions);
		words.addAll(this.moods);
		words.addAll(this.genres);
		this.myWords = words;
	}

	/**
	 * 완독(COMPLETED) → 읽는 중(READING)으로 되돌린다. 실수로 완독 처리한 경우용.
	 * - endDate는 비운다: 완독일 기준 통계(월별 서재·북박스)와 완독 정렬에서 빠지도록.
	 * - 별점·한줄평·감상 태그·완독량은 남긴다: 되돌리기를 잘못 눌러도 리뷰가 사라지지 않고,
	 *   다시 완독할 때 완독 화면이 이 값으로 폼을 채운다. 읽는 중 목록/화면에서는 이 값들을 쓰지 않는다.
	 */
	public void reopen() {
		this.status = ReadingStatus.READING;
		this.endDate = null;
	}

	public enum ReadingStatus {
		WISHLIST, READING, COMPLETED
	}
}
