package com.booktalk.domain.report.dto;

import com.booktalk.domain.report.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** messageId가 있으면 메시지 신고(대상은 작성자), 없으면 targetUserId 사용자 신고. */
public record ReportCreateRequest(
		Long messageId,
		Long targetUserId,
		@NotNull(message = "신고 사유를 골라주세요.")
		ReportReason reason,
		@Size(max = 500, message = "500자 이내로 입력해주세요.")
		String detail
) {
}
