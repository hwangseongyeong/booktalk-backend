-- 예스24 보강 정보: 장르 통계용 카테고리(관리분류 원문), 책등 이미지, 상품 링크.
-- 책 등록 시 예스24 상품 상세(ISBN13)로 채운다.
ALTER TABLE books
    ADD COLUMN category       VARCHAR(255) NULL,
    ADD COLUMN side_cover_url VARCHAR(512) NULL,
    ADD COLUMN yes24_url      VARCHAR(512) NULL;
