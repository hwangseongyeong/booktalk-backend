package com.booktalk.domain.report;

import com.booktalk.domain.admin.AdminAuditService;
import com.booktalk.domain.admin.dto.AdminPage;
import com.booktalk.domain.meeting.MeetingMemberRepository;
import com.booktalk.domain.meeting.chat.MeetingChatMessage;
import com.booktalk.domain.meeting.chat.MeetingChatMessageRepository;
import com.booktalk.domain.report.dto.AdminReportItem;
import com.booktalk.domain.report.dto.ReportCreateRequest;
import com.booktalk.domain.user.User;
import com.booktalk.domain.user.UserRepository;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

	private final ReportRepository reportRepository;
	private final MeetingChatMessageRepository chatMessageRepository;
	private final MeetingMemberRepository meetingMemberRepository;
	private final UserRepository userRepository;
	private final CurrentUserResolver currentUserResolver;
	private final AdminAuditService adminAuditService;

	/** 신고 접수. 같은 대상을 다시 신고하면 새로 쌓지 않고 성공 처리한다. */
	@Transactional
	public void create(ReportCreateRequest request) {
		User me = currentUserResolver.getCurrentUser();
		String detail = request.detail() == null || request.detail().isBlank() ? null : request.detail().strip();
		if (request.messageId() != null) {
			reportMessage(me, request.messageId(), request.reason(), detail);
		} else if (request.targetUserId() != null) {
			reportUser(me, request.targetUserId(), request.reason(), detail);
		} else {
			throw new IllegalArgumentException("신고할 대상이 없습니다.");
		}
	}

	private void reportMessage(User me, Long messageId, ReportReason reason, String detail) {
		MeetingChatMessage message = chatMessageRepository.findById(messageId)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 메시지입니다."));
		// 내가 볼 수 없는 모임의 메시지를 id로 찔러보지 못하게 한다
		if (!meetingMemberRepository.existsByMeetingAndUser(message.getMeeting(), me)) {
			throw new IllegalStateException("참여 중인 모임의 메시지만 신고할 수 있어요.");
		}
		if (!MeetingChatMessage.TYPE_TEXT.equals(message.getMessageType())) {
			throw new IllegalArgumentException("이 메시지는 신고할 수 없어요.");
		}
		requireNotMe(me, message.getUser());
		if (!reportRepository.existsByReporterAndMessageId(me, messageId)) {
			reportRepository.save(Report.ofMessage(me, message, reason, detail));
		}
	}

	private void reportUser(User me, Long targetUserId, ReportReason reason, String detail) {
		User target = userRepository.findById(targetUserId)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 사용자입니다."));
		requireNotMe(me, target);
		if (!reportRepository.existsByReporterAndTargetUserAndMessageIdIsNullAndResolvedAtIsNull(me, target)) {
			reportRepository.save(Report.ofUser(me, target, reason, detail));
		}
	}

	private static void requireNotMe(User me, User target) {
		if (me.getId().equals(target.getId())) {
			throw new IllegalArgumentException("나를 신고할 수는 없어요.");
		}
	}

	public AdminPage<AdminReportItem> list(boolean includeResolved, Pageable pageable) {
		return AdminPage.of((includeResolved
				? reportRepository.findAllBy(pageable)
				: reportRepository.findByResolvedAtIsNull(pageable)).map(AdminReportItem::from));
	}

	@Transactional
	public void resolve(Long id) {
		Report report = reportRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("신고를 찾을 수 없습니다."));
		report.resolve();
		adminAuditService.record("RESOLVE_REPORT", "REPORT", String.valueOf(id), report.getReason().name());
	}
}
