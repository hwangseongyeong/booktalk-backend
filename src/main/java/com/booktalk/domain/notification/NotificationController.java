package com.booktalk.domain.notification;

import com.booktalk.domain.notification.dto.NotificationListResponse;
import com.booktalk.domain.notification.dto.NotificationResponse;
import com.booktalk.domain.notification.dto.UnreadCountResponse;
import com.booktalk.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

	private final NotificationService notificationService;

	/** 내 알림 목록(최신 50개) + 안 읽은 개수 */
	@GetMapping
	public ApiResponse<NotificationListResponse> list() {
		return ApiResponse.success(notificationService.list());
	}

	/** 안 읽은 알림 개수(헤더 알림 배지용) */
	@GetMapping("/unread-count")
	public ApiResponse<UnreadCountResponse> unreadCount() {
		return ApiResponse.success(notificationService.unreadCount());
	}

	/** 알림 하나 읽음 */
	@PostMapping("/{id}/read")
	public ApiResponse<NotificationResponse> markRead(@PathVariable Long id) {
		return ApiResponse.success(notificationService.markRead(id));
	}

	/** 모두 읽음 */
	@PostMapping("/read-all")
	public ApiResponse<Void> markAllRead() {
		notificationService.markAllRead();
		return ApiResponse.success();
	}

	/** 모임 알림 읽음(채팅방에 들어갔을 때) */
	@PostMapping("/meetings/{meetingId}/read")
	public ApiResponse<Void> markMeetingRead(@PathVariable Long meetingId) {
		notificationService.markMeetingRead(meetingId);
		return ApiResponse.success();
	}
}
