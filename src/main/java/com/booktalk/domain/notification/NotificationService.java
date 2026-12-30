package com.booktalk.domain.notification;

import com.booktalk.domain.block.UserBlockRepository;
import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.meeting.MeetingMember;
import com.booktalk.domain.meeting.chat.MeetingChatMessage;
import com.booktalk.domain.notification.dto.NotificationListResponse;
import com.booktalk.domain.notification.dto.NotificationResponse;
import com.booktalk.domain.notification.dto.UnreadCountResponse;
import com.booktalk.domain.user.User;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

	private final NotificationRepository notificationRepository;
	private final CurrentUserResolver currentUserResolver;
	private final UserBlockRepository userBlockRepository;

	/**
	 * 모임 채팅 메시지 알림을 보낸 사람을 뺀 멤버들에게 남긴다.
	 * 알림을 끈 사용자·탈퇴한 사용자·보낸 사람을 차단한 사용자는 뺀다. 메시지 저장과 같은 트랜잭션에서 호출한다.
	 */
	@Transactional
	public void notifyChatMessage(Meeting meeting, User sender, MeetingChatMessage message) {
		String content = previewOf(message);
		Set<Long> blockerIds = userBlockRepository.findBlockerIds(sender.getId());
		List<Notification> notifications = meeting.getMembers().stream()
				.map(MeetingMember::getUser)
				.filter(u -> !u.getId().equals(sender.getId()))
				.filter(u -> u.isNotificationEnabled() && !u.isWithdrawn())
				.filter(u -> !blockerIds.contains(u.getId()))
				.map(u -> Notification.chatMessage(u, meeting.getId(), message.getId(),
						meeting.getName(), sender.getNickname(), content))
				.toList();
		if (!notifications.isEmpty()) {
			notificationRepository.saveAll(notifications);
		}
	}

	/** 메시지가 지워지면 그 메시지 알림도 지운다. */
	@Transactional
	public void deleteForMessage(Long messageId) {
		notificationRepository.deleteByMessageId(messageId);
	}

	public NotificationListResponse list() {
		User me = currentUserResolver.getCurrentUser();
		List<NotificationResponse> items = notificationRepository.findTop50ByUserOrderByIdDesc(me).stream()
				.map(NotificationResponse::from)
				.toList();
		return new NotificationListResponse(items, notificationRepository.countByUserAndReadAtIsNull(me));
	}

	public UnreadCountResponse unreadCount() {
		User me = currentUserResolver.getCurrentUser();
		return new UnreadCountResponse(notificationRepository.countByUserAndReadAtIsNull(me));
	}

	@Transactional
	public NotificationResponse markRead(Long id) {
		User me = currentUserResolver.getCurrentUser();
		Notification n = notificationRepository.findByIdAndUser(id, me)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 알림입니다. id=" + id));
		n.markRead();
		return NotificationResponse.from(n);
	}

	@Transactional
	public void markAllRead() {
		notificationRepository.markAllRead(currentUserResolver.getCurrentUser(), LocalDateTime.now());
	}

	/** 채팅방에 들어가면 그 모임 알림은 읽은 것으로 처리한다. */
	@Transactional
	public void markMeetingRead(Long meetingId) {
		notificationRepository.markMeetingRead(currentUserResolver.getCurrentUser(), meetingId, LocalDateTime.now());
	}

	/** 알림에 보일 내용. 글이 없으면 첨부 종류로 대신한다. */
	static String previewOf(MeetingChatMessage m) {
		if (m.getContent() != null && !m.getContent().isBlank()) {
			return m.getContent();
		}
		if ("IMAGE".equals(m.getAttachmentType())) {
			return "사진을 보냈어요.";
		}
		if (m.getAttachmentUrl() != null) {
			return "파일을 보냈어요.";
		}
		return "";
	}
}
