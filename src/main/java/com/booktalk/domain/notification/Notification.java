package com.booktalk.domain.notification;

import com.booktalk.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 사용자 알림. 지금은 함께 북톡(모임 채팅)의 다른 사람 메시지만 남긴다(type=CHAT_MESSAGE).
 * 모임 이름·보낸 사람·내용은 알림 시점 스냅샷이라 조인 없이 목록을 그린다.
 */
@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

	public static final String TYPE_CHAT_MESSAGE = "CHAT_MESSAGE";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** 받는 사람 */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id")
	private User user;

	@Column(nullable = false, length = 30)
	private String type;

	private Long meetingId;

	private Long messageId;

	@Column(length = 100)
	private String meetingName;

	@Column(length = 50)
	private String actorNickname;

	@Column(length = 1000)
	private String content;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	private LocalDateTime readAt;

	public static Notification chatMessage(User recipient, Long meetingId, Long messageId,
			String meetingName, String actorNickname, String content) {
		Notification n = new Notification();
		n.user = recipient;
		n.type = TYPE_CHAT_MESSAGE;
		n.meetingId = meetingId;
		n.messageId = messageId;
		n.meetingName = meetingName;
		n.actorNickname = actorNickname;
		n.content = content;
		n.createdAt = LocalDateTime.now();
		return n;
	}

	public boolean isRead() {
		return this.readAt != null;
	}

	public void markRead() {
		if (this.readAt == null) {
			this.readAt = LocalDateTime.now();
		}
	}
}
