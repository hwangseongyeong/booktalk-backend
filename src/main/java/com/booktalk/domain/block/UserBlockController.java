package com.booktalk.domain.block;

import com.booktalk.domain.block.dto.BlockedUserResponse;
import com.booktalk.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 사용자 차단/해제와 내가 차단한 목록. */
@RestController
@RequestMapping("/api/v1/blocks")
@RequiredArgsConstructor
public class UserBlockController {

	private final UserBlockService userBlockService;

	@GetMapping
	public ApiResponse<List<BlockedUserResponse>> list() {
		return ApiResponse.success(userBlockService.list());
	}

	@PostMapping("/{userId}")
	public ApiResponse<Void> block(@PathVariable Long userId) {
		userBlockService.block(userId);
		return ApiResponse.success();
	}

	@DeleteMapping("/{userId}")
	public ApiResponse<Void> unblock(@PathVariable Long userId) {
		userBlockService.unblock(userId);
		return ApiResponse.success();
	}
}
