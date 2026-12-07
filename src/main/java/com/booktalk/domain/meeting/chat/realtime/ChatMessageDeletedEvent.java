package com.booktalk.domain.meeting.chat.realtime;

/**
 * 채팅 메시지가 삭제(soft-delete)된 뒤 발행되는 애플리케이션 이벤트.
 * 트랜잭션 커밋 이후 WebSocket으로 브로드캐스트돼, 다른 참여자 화면에서도 메시지가 사라진다.
 */
public record ChatMessageDeletedEvent(Long meetingId, Long messageId) {
}
