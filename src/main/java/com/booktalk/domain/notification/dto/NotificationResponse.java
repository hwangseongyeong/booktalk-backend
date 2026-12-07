package com.booktalk.domain.notification.dto;

import com.booktalk.domain.notification.Notification;

import java.time.LocalDateTime;

public record NotificationResponse(
		Long id,
		String type,
		Long meetingId,
		Long messageId,
		String meetingName,
		String actorNickname,
		String content,
		LocalDateTime createdAt,
		boolean read
) {
	public static NotificationResponse from(Notification n) {
		return new NotificationResponse(n.getId(), n.getType(), n.getMeetingId(), n.getMessageId(),
				n.getMeetingName(), n.getActorNickname(), n.getContent(), n.getCreatedAt(), n.isRead());
	}
}
