package com.booktalk.domain.meeting.chat;

import com.booktalk.domain.meeting.Meeting;
import com.booktalk.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 모임 참여자 간 채팅 메시지. 참여자(host 포함)만 작성할 수 있다(검증은 서비스에서).
 */
@Entity
@Table(name = "meeting_chat_messages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingChatMessage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "meeting_id", nullable = false)
	private Meeting meeting;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	// 첨부만 있는 메시지(사진/파일)를 허용하므로 nullable. 본문·첨부 중 하나는 있어야 함(검증은 서비스).
	@Column(length = 1000)
	private String content;

	// ----- 첨부(사진/파일) -----
	@Column(length = 512)
	private String attachmentUrl;

	@Column(length = 16)
	private String attachmentType; // IMAGE | FILE

	@Column(length = 255)
	private String attachmentName; // 원본 파일명

	private Long attachmentSize; // bytes

	@Column(nullable = false)
	private LocalDateTime createdAt;

	// TEXT(일반) | BOOK_CHANGE(모임장이 다음 책을 정함 — 채팅에 구분선으로 표시)
	@Column(name = "message_type", nullable = false, length = 20)
	private String messageType = TYPE_TEXT;

	// BOOK_CHANGE일 때 이전/다음 책 제목 스냅샷
	@Column(length = 255)
	private String prevBookTitle;

	@Column(length = 255)
	private String nextBookTitle;

	public static final String TYPE_TEXT = "TEXT";
	public static final String TYPE_BOOK_CHANGE = "BOOK_CHANGE";
	public static final String TYPE_HOST_CHANGE = "HOST_CHANGE";
	public static final String TYPE_MEETING_CLOSE = "MEETING_CLOSE";

	// 모더레이션 soft-delete. true면 대화방 조회에서 숨긴다(복구 가능).
	@Column(nullable = false)
	private boolean deleted = false;

	@Builder
	public MeetingChatMessage(Meeting meeting, User user, String content,
			String attachmentUrl, String attachmentType, String attachmentName, Long attachmentSize) {
		this.meeting = meeting;
		this.user = user;
		this.content = content;
		this.attachmentUrl = attachmentUrl;
		this.attachmentType = attachmentType;
		this.attachmentName = attachmentName;
		this.attachmentSize = attachmentSize;
		this.createdAt = LocalDateTime.now();
	}

	/** 모임장 넘기기·모임 끝내기 같은 시스템 메시지. 작성자는 행동한 사람, content는 화면에 그대로 보이는 문장. */
	public static MeetingChatMessage system(Meeting meeting, User actor, String type, String content) {
		MeetingChatMessage m = MeetingChatMessage.builder().meeting(meeting).user(actor).content(content).build();
		m.messageType = type;
		return m;
	}

	/** 다음 책 정하기 시스템 메시지. 작성자는 책을 정한 모임장. content는 목록 미리보기·관리자 화면용 문장. */
	public static MeetingChatMessage bookChange(Meeting meeting, User host, String prevBookTitle, String nextBookTitle) {
		MeetingChatMessage m = MeetingChatMessage.builder()
				.meeting(meeting)
				.user(host)
				.content(host.getNickname() + "님이 다음 책을 『" + nextBookTitle + "』(으)로 정했어요")
				.build();
		m.messageType = TYPE_BOOK_CHANGE;
		m.prevBookTitle = prevBookTitle;
		m.nextBookTitle = nextBookTitle;
		return m;
	}

	public boolean isDeleted() {
		return this.deleted;
	}

	public void softDelete() {
		this.deleted = true;
	}
}
