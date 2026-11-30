package com.booktalk.domain.book;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "books")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Book {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(unique = true)
	private String isbn;

	@Column(nullable = false)
	private String title;

	private String author;

	private String publisher;

	private String coverImageUrl;

	private Integer pageCount;

	// 책등 시각화 관련 (도서 최초 등록 시 1회 생성 후 캐싱)
	private String spineImageUrl;

	private String primaryColor; // #RRGGBB

	private String accentColor; // #RRGGBB

	// 예스24 보강 정보 (책 등록 시 ISBN13으로 1회 조회)
	private String category; // 예스24 관리분류 원문 — 장르 통계용

	private String sideCoverUrl; // 예스24 책등 이미지(실물 책등 사진)

	// 숫자 뒤 대문자는 기본 네이밍 전략이 '_'를 넣지 않아(yes24url) 컬럼명을 명시한다.
	@Column(name = "yes24_url")
	private String yes24Url; // 예스24 상품 상세 링크(약관상 도서 상세에서 연결)

	@Builder
	public Book(String isbn, String title, String author, String publisher,
				String coverImageUrl, Integer pageCount) {
		this.isbn = isbn;
		this.title = title;
		this.author = author;
		this.publisher = publisher;
		this.coverImageUrl = coverImageUrl;
		this.pageCount = pageCount;
	}

	public void updateSpineAssets(String spineImageUrl, String primaryColor, String accentColor) {
		this.spineImageUrl = spineImageUrl;
		this.primaryColor = primaryColor;
		this.accentColor = accentColor;
	}

	/**
	 * 예스24 상품 상세로 책 정보를 통째로 덮어쓴다(관리자 일괄 갱신). 예스24 값이 비어 있는 항목은 기존 값을 둔다.
	 * 표지가 바뀌면 책등 색을 비워 새 표지 기준으로 다시 뽑게 한다.
	 *
	 * @param isbn13 정규화한 ISBN13. null이면 ISBN은 바꾸지 않는다(다른 책이 이미 쓰는 경우 등).
	 * @return 표지가 바뀌었는지
	 */
	public boolean refreshFromYes24(String isbn13, String title, String author, String publisher, String coverUrl,
			String category, String sideCoverUrl, String yes24Url, Integer pageCount) {
		if (isbn13 != null) this.isbn = isbn13;
		if (title != null) this.title = title;
		if (author != null) this.author = author;
		if (publisher != null) this.publisher = publisher;
		if (category != null) this.category = category;
		if (sideCoverUrl != null) this.sideCoverUrl = sideCoverUrl;
		if (yes24Url != null) this.yes24Url = yes24Url;
		if (pageCount != null) this.pageCount = pageCount;
		boolean coverChanged = coverUrl != null && !coverUrl.equals(this.coverImageUrl);
		if (coverChanged) {
			this.coverImageUrl = coverUrl;
			this.primaryColor = null;
			this.accentColor = null;
			this.spineImageUrl = null;
		}
		return coverChanged;
	}

	/** 예스24 조회 결과를 반영한다. 페이지 수는 비어 있을 때만 채운다. */
	public void applyYes24Detail(String category, String sideCoverUrl, String yes24Url, Integer pageCount) {
		this.category = category;
		this.sideCoverUrl = sideCoverUrl;
		this.yes24Url = yes24Url;
		if (this.pageCount == null && pageCount != null) {
			this.pageCount = pageCount;
		}
	}
}
