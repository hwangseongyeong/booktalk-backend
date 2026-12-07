package com.booktalk.domain.meeting.chat;

import com.booktalk.domain.meeting.chat.dto.MeetingChatMessageResponse;
import com.booktalk.domain.meeting.chat.dto.MeetingChatReactRequest;
import com.booktalk.domain.meeting.chat.dto.MeetingChatReactionsResponse;
import com.booktalk.domain.meeting.chat.dto.MeetingChatSendRequest;
import com.booktalk.domain.meeting.chat.dto.MeetingNextBookRequest;
import com.booktalk.global.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/meetings/{meetingId}/messages")
@RequiredArgsConstructor
public class MeetingChatController {

	private final MeetingChatService chatService;

	/** 모임 메시지 목록. afterId가 있으면 그 이후 새 메시지만(폴링). */
	@GetMapping
	public ApiResponse<List<MeetingChatMessageResponse>> list(
			@PathVariable Long meetingId,
			@RequestParam(required = false) Long afterId
	) {
		return ApiResponse.success(chatService.getMessages(meetingId, afterId));
	}

	/** 메시지 전송 */
	@PostMapping
	public ApiResponse<MeetingChatMessageResponse> send(
			@PathVariable Long meetingId,
			@Valid @RequestBody MeetingChatSendRequest request
	) {
		return ApiResponse.success(chatService.send(meetingId, request));
	}

	/** 다음 책 정하기(모임장). 모임 책을 바꾸고 채팅에 남긴 시스템 메시지를 반환한다. */
	@PostMapping("/next-book")
	public ApiResponse<MeetingChatMessageResponse> nextBook(
			@PathVariable Long meetingId,
			@Valid @RequestBody MeetingNextBookRequest request
	) {
		return ApiResponse.success(chatService.changeBook(meetingId, request));
	}

	/** 내 메시지 삭제(보낸 사람만). 다른 참여자에게는 실시간으로 삭제가 전달된다. */
	@DeleteMapping("/{messageId}")
	public ApiResponse<Void> delete(@PathVariable Long meetingId, @PathVariable Long messageId) {
		chatService.delete(meetingId, messageId);
		return ApiResponse.success();
	}

	/** 최근 메시지 윈도우의 리액션 집계(폴링으로 기존 메시지 변경분 반영용). */
	@GetMapping("/reactions")
	public ApiResponse<MeetingChatReactionsResponse> reactions(@PathVariable Long meetingId) {
		return ApiResponse.success(chatService.getReactions(meetingId));
	}

	/** 메시지 이모지 리액션 토글(추가/교체/취소). 갱신된 메시지를 반환한다. */
	@PostMapping("/{messageId}/reactions")
	public ApiResponse<MeetingChatMessageResponse> react(
			@PathVariable Long meetingId,
			@PathVariable Long messageId,
			@Valid @RequestBody MeetingChatReactRequest request
	) {
		return ApiResponse.success(chatService.react(meetingId, messageId, request));
	}
}
