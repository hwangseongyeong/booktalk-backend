package com.booktalk.domain.report;

/** 신고 사유. 화면 문구는 프런트가 정한다. */
public enum ReportReason {
	ABUSE,      // 욕설·비방·괴롭힘
	SEXUAL,     // 음란·선정적
	SPAM,       // 광고·도배
	PRIVACY,    // 개인정보 노출
	COPYRIGHT,  // 저작권 침해
	OTHER
}
