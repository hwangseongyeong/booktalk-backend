package com.booktalk.domain.feedback;

import com.booktalk.domain.admin.dto.AdminPage;
import com.booktalk.domain.feedback.dto.AdminFeedbackItem;
import com.booktalk.domain.feedback.dto.FeedbackCreateRequest;
import com.booktalk.global.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

/**
 * 피드백 보내기(사용자) / 피드백 목록(어드민).
 * 어드민 경로 인가는 SecurityConfig(/api/v1/admin/** → ADMIN)에서 처리.
 */
@RestController
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping("/api/v1/feedbacks")
    public ApiResponse<Void> create(@Valid @RequestBody FeedbackCreateRequest request) {
        feedbackService.create(request);
        return ApiResponse.success();
    }

    @GetMapping("/api/v1/admin/feedbacks")
    public ApiResponse<AdminPage<AdminFeedbackItem>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "id"));
        return ApiResponse.success(feedbackService.list(pageable));
    }
}
