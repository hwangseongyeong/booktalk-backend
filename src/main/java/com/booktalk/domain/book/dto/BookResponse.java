package com.booktalk.domain.book.dto;

import com.booktalk.domain.book.Book;

public record BookResponse(
        Long id,
        String isbn,
        String title,
        String author,
        String publisher,
        String coverImageUrl,
        Integer pageCount,
        String spineImageUrl,
        String primaryColor,
        String accentColor,
        /** 예스24 관리분류 원문(장르 통계용). 미보강 시 null */
        String category,
        /** 장르 통계용 표시 이름 — category에서 '국내도서-' 같은 대분류를 뗀 값(예: 소설/시/희곡) */
        String genre,
        /** 예스24 책등 이미지(실물). 미보강 시 null. spineImageUrl(자체 렌더 SVG)과 별개 */
        String sideCoverUrl,
        /** 예스24 상품 상세 링크. 미보강 시 null */
        String yes24Url
) {
    public static BookResponse from(Book book) {
        return new BookResponse(
                book.getId(),
                book.getIsbn(),
                book.getTitle(),
                book.getAuthor(),
                book.getPublisher(),
                book.getCoverImageUrl(),
                book.getPageCount(),
                // 책등은 저장하지 않고 실시간 렌더하므로, 저장된 URL 대신 실시간 엔드포인트 경로를 내려준다.
                "/api/v1/books/" + book.getId() + "/spine.svg",
                book.getPrimaryColor(),
                book.getAccentColor(),
                book.getCategory(),
                toGenre(book.getCategory()),
                book.getSideCoverUrl(),
                book.getYes24Url()
        );
    }

    /**
     * 예스24 관리분류는 '국내도서-소설/시/희곡', '외국도서-유아/어린이-학습보조교재'처럼 '-'로 이어진다.
     * 2단계(분야)만 남긴다. 국내도서 2단계 27개 이름에는 '-'가 없다(3단계 이하에는 '0-3세' 등 있음).
     */
    static String toGenre(String category) {
        if (category == null || category.isBlank()) return null;
        String[] parts = category.split("-");
        String genre = (parts.length >= 2) ? parts[1] : parts[0];
        return genre.isBlank() ? null : genre.trim();
    }
}
