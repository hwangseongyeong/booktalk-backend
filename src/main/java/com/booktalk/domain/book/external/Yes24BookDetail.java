package com.booktalk.domain.book.external;

/**
 * 예스24 상품 상세에서 우리가 쓰는 값.
 *
 * @param category      예스24 관리분류(goodsSortNm) 원문. 장르 통계에 사용한다.
 * @param sideCoverUrl  책등 이미지 URL. 이미지가 없는 상품은 예스24가 대체 이미지를 준다.
 * @param link      예스24 상품 상세 URL. 약관상 도서 상세 영역에서 이 페이지로 연결해야 한다.
 * @param pageCount 페이지 수(없으면 null)
 */
public record Yes24BookDetail(String category, String sideCoverUrl, String link, Integer pageCount,
                              String title, String author, String publisher, String coverUrl) {

    public Yes24BookDetail(String category, String sideCoverUrl, String link, Integer pageCount) {
        this(category, sideCoverUrl, link, pageCount, null, null, null, null);
    }
}
