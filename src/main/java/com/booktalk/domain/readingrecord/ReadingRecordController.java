package com.booktalk.domain.readingrecord;

import com.booktalk.domain.readingrecord.dto.ReadingRecordCompleteRequest;
import com.booktalk.domain.readingrecord.dto.ReadingRecordResponse;
import com.booktalk.domain.readingrecord.dto.ReadingRecordStartRequest;
import com.booktalk.global.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reading-records")
@RequiredArgsConstructor
public class ReadingRecordController {

    private final ReadingRecordService readingRecordService;

    /** 책 읽기 시작(등록) */
    @PostMapping
    public ApiResponse<ReadingRecordResponse> start(@Valid @RequestBody ReadingRecordStartRequest request) {
        return ApiResponse.success(readingRecordService.start(request));
    }

    /** 읽고 싶은 책 담기(WISHLIST로 등록) */
    @PostMapping("/wishlist")
    public ApiResponse<ReadingRecordResponse> addToWishlist(@Valid @RequestBody ReadingRecordStartRequest request) {
        return ApiResponse.success(readingRecordService.addToWishlist(request));
    }

    /** 읽고 싶은 책 → 읽기 시작(READING) 전환 */
    @PatchMapping("/{id}/start")
    public ApiResponse<ReadingRecordResponse> startReading(@PathVariable Long id) {
        return ApiResponse.success(readingRecordService.startReading(id));
    }

    /** 완독 처리(별점/한줄메모 포함) */
    @PatchMapping("/{id}/complete")
    public ApiResponse<ReadingRecordResponse> complete(
            @PathVariable Long id,
            @RequestBody ReadingRecordCompleteRequest request
    ) {
        return ApiResponse.success(readingRecordService.complete(id, request));
    }

    /** 완독 → 읽는 중으로 되돌리기(실수로 완독 처리한 경우). 리뷰 값은 남기고 완독일만 비운다. */
    @PatchMapping("/{id}/reopen")
    public ApiResponse<ReadingRecordResponse> reopen(@PathVariable Long id) {
        return ApiResponse.success(readingRecordService.reopen(id));
    }

    /** 독서 기록 삭제 — 담아둔·독서중·완독 모두 삭제할 수 있다. */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> cancelReading(@PathVariable Long id) {
        readingRecordService.cancelReading(id);
        return ApiResponse.success();
    }

    /** 내 독서 기록 목록. status=READING|COMPLETED 로 필터링 가능 */
    @GetMapping
    public ApiResponse<List<ReadingRecordResponse>> getMyRecords(
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.success(readingRecordService.getMyRecords(status));
    }
}
