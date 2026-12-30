package com.booktalk.domain.block.dto;

import com.booktalk.domain.block.UserBlock;
import com.booktalk.domain.user.User;

import java.time.LocalDateTime;

public record BlockedUserResponse(Long userId, String nickname, String profileImageUrl, String profileColor,
		LocalDateTime blockedAt) {
	public static BlockedUserResponse from(UserBlock b) {
		User u = b.getBlocked();
		return new BlockedUserResponse(u.getId(), u.getNickname(), u.getProfileImageUrl(), u.getProfileColor(),
				b.getCreatedAt());
	}
}
