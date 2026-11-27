package com.booktalk.domain.book.dto;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.external.ExternalBookInfo;

/**
 * 도서 검색 결과 한 건.
 * id가 있으면 이미 로컬 DB에 등록된 책(바로 읽기 시작 가능), null이면 외부 API에서만 찾은 책(등록부터 필요).
 */
public record BookSearchResultResponse(
        Long id,
        String source, // "LOCAL" | "YES24" | "KAKAO"(예스24 장애 시 대체)
        String isbn,
        String title,
        String author,
        String publisher,
        String coverImageUrl,
        /** 예스24 상품 상세 링크 — 약관상 도서 정보 화면에서 연결. 없으면 null */
        String yes24Url
) {
    public static BookSearchResultResponse fromLocal(Book book) {
        return new BookSearchResultResponse(
                book.getId(),
                "LOCAL",
                book.getIsbn(),
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                book.getCoverImageUrl(),
                book.getYes24Url()
        );
    }

    public static BookSearchResultResponse fromExternal(String source, ExternalBookInfo info) {
        return new BookSearchResultResponse(
                null,
                source,
                info.isbn(),
                info.title(),
                info.author(),
                info.publisher(),
                info.coverImageUrl(),
                info.yes24Url()
        );
    }
}
