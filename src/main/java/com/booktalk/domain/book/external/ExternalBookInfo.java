package com.booktalk.domain.book.external;

/** 외부 API(예스24·카카오 책 검색)에서 가져온, 아직 우리 DB에는 없는 책 정보. */
public record ExternalBookInfo(
        String isbn,
        String title,
        String author,
        String publisher,
        String coverImageUrl,
        /** 예스24 상품 상세 링크(예스24 결과만, 카카오는 null) */
        String yes24Url
) {
}
