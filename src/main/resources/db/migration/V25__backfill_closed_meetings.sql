-- V24 보정: V24 이전에 이미 끝난 모임은 closed_at이 비어 있고, 함께 읽은 책 이력이 '지금 읽는 중'(ended_at NULL)으로 남았다.
-- 종료 시각을 정확히 알 수 없으므로 마지막 대화 시각(없으면 모임 생성 시각)으로 채운다.
UPDATE meetings m
SET m.closed_at = COALESCE(
        (SELECT MAX(c.created_at) FROM meeting_chat_messages c WHERE c.meeting_id = m.id),
        m.created_at)
WHERE m.status = 'CLOSED' AND m.closed_at IS NULL;

UPDATE meeting_books mb
JOIN meetings m ON m.id = mb.meeting_id
SET mb.ended_at = m.closed_at
WHERE m.status = 'CLOSED' AND mb.ended_at IS NULL;
