package com.booktalk.domain.report.dto;

import com.booktalk.domain.report.Report;

import java.time.LocalDateTime;

public record AdminReportItem(Long id, Long reporterId, String reporterNickname, Long targetUserId,
		String targetNickname, Long meetingId, Long messageId, String reason, String detail, String content,
		String attachmentUrl, LocalDateTime createdAt, LocalDateTime resolvedAt) {
	public static AdminReportItem from(Report r) {
		return new AdminReportItem(r.getId(), r.getReporter().getId(), r.getReporter().getNickname(),
				r.getTargetUser().getId(), r.getTargetUser().getNickname(), r.getMeetingId(), r.getMessageId(),
				r.getReason().name(), r.getDetail(), r.getContentSnapshot(), r.getAttachmentUrl(),
				r.getCreatedAt(), r.getResolvedAt());
	}
}
