package com.booktalk.domain.book;

import com.booktalk.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 도서 유지보수용 관리자 엔드포인트. 인증은 SpineAdminController와 같이 X-Admin-Token(=admin.api-token).
 */
@RestController
@RequestMapping("/api/v1/admin/books")
@RequiredArgsConstructor
public class BookAdminController {

    private final BookCategoryBackfillService backfillService;
    private final BookYes24RefreshService yes24RefreshService;

    @Value("${admin.api-token:}")
    private String adminApiToken;

    /** 카테고리가 비어 있는 기존 책을 예스24로 일괄 보강한다. */
    @PostMapping("/categories/backfill")
    public ResponseEntity<?> backfillCategories(
            @RequestHeader(value = "X-Admin-Token", required = false) String token) {
        if (adminApiToken == null || adminApiToken.isBlank() || !adminApiToken.equals(token)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("유효한 관리자 토큰이 필요합니다."));
        }
        return ResponseEntity.ok(ApiResponse.success(backfillService.backfill()));
    }

    /** 모든 책 정보를 예스24 상품 상세로 덮어쓴다(제목·저자·출판사·표지·카테고리·책등 사진·링크·쪽수). */
    @PostMapping("/yes24/refresh")
    public ResponseEntity<?> refreshAllFromYes24(
            @RequestHeader(value = "X-Admin-Token", required = false) String token) {
        if (adminApiToken == null || adminApiToken.isBlank() || !adminApiToken.equals(token)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("유효한 관리자 토큰이 필요합니다."));
        }
        return ResponseEntity.ok(ApiResponse.success(yes24RefreshService.refreshAll()));
    }
}
