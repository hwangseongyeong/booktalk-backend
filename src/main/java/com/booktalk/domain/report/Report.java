package com.booktalk.domain.report;

import com.booktalk.domain.meeting.chat.MeetingChatMessage;
import com.booktalk.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 사용자 신고 / 채팅 메시지 신고. 어드민 > 신고에서 확인하고 처리한다. */
@Entity
@Table(name = "reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "reporter_id")
	private User reporter;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "target_user_id")
	private User targetUser;

	private Long meetingId;

	private Long messageId; // null이면 사용자 신고

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ReportReason reason;

	@Column(length = 500)
	private String detail;

	// 신고 시점 스냅샷(작성자가 메시지를 지워도 검토할 수 있게)
	@Column(length = 1000)
	private String contentSnapshot;

	@Column(length = 512)
	private String attachmentUrl;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	private LocalDateTime resolvedAt;

	private Report(User reporter, User targetUser, ReportReason reason, String detail) {
		this.reporter = reporter;
		this.targetUser = targetUser;
		this.reason = reason;
		this.detail = detail;
		this.createdAt = LocalDateTime.now();
	}

	public static Report ofUser(User reporter, User target, ReportReason reason, String detail) {
		return new Report(reporter, target, reason, detail);
	}

	public static Report ofMessage(User reporter, MeetingChatMessage message, ReportReason reason, String detail) {
		Report r = new Report(reporter, message.getUser(), reason, detail);
		r.meetingId = message.getMeeting().getId();
		r.messageId = message.getId();
		r.contentSnapshot = message.getContent();
		r.attachmentUrl = message.getAttachmentUrl();
		return r;
	}

	public void resolve() {
		if (this.resolvedAt == null) {
			this.resolvedAt = LocalDateTime.now();
		}
	}
}
