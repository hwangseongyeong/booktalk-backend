package com.booktalk.domain.report;

import com.booktalk.domain.admin.dto.AdminPage;
import com.booktalk.domain.report.dto.AdminReportItem;
import com.booktalk.domain.report.dto.ReportCreateRequest;
import com.booktalk.global.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

/**
 * 신고하기(사용자) / 신고 목록·처리(어드민).
 * 어드민 경로 인가는 SecurityConfig(/api/v1/admin/** → ADMIN)에서 처리.
 */
@RestController
@RequiredArgsConstructor
public class ReportController {

	private final ReportService reportService;

	@PostMapping("/api/v1/reports")
	public ApiResponse<Void> create(@Valid @RequestBody ReportCreateRequest request) {
		reportService.create(request);
		return ApiResponse.success();
	}

	@GetMapping("/api/v1/admin/reports")
	public ApiResponse<AdminPage<AdminReportItem>> list(
			@RequestParam(defaultValue = "false") boolean includeResolved,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
				Sort.by(Sort.Direction.DESC, "id"));
		return ApiResponse.success(reportService.list(includeResolved, pageable));
	}

	@PatchMapping("/api/v1/admin/reports/{id}/resolve")
	public ApiResponse<Void> resolve(@PathVariable Long id) {
		reportService.resolve(id);
		return ApiResponse.success();
	}
}
