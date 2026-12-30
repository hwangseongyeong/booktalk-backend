-- 신고·차단 (스토어 심사 지침 1.2: 사용자 콘텐츠 신고 수단, 악성 사용자 차단)

-- 차단: blocker에게는 blocked의 모임 채팅 메시지와 알림이 보이지 않는다.
CREATE TABLE user_blocks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    blocker_id BIGINT NOT NULL,
    blocked_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT uq_user_blocks UNIQUE (blocker_id, blocked_id),
    CONSTRAINT fk_user_blocks_blocker FOREIGN KEY (blocker_id) REFERENCES users(id),
    CONSTRAINT fk_user_blocks_blocked FOREIGN KEY (blocked_id) REFERENCES users(id)
);

-- 신고: message_id가 있으면 메시지 신고, 없으면 사용자 신고.
-- 작성자가 나중에 메시지를 지워도 검토할 수 있게 신고 시점 내용을 스냅샷으로 남긴다.
CREATE TABLE reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reporter_id BIGINT NOT NULL,
    target_user_id BIGINT NOT NULL,
    meeting_id BIGINT NULL,
    message_id BIGINT NULL,
    reason VARCHAR(30) NOT NULL,
    detail VARCHAR(500) NULL,
    content_snapshot VARCHAR(1000) NULL,
    attachment_url VARCHAR(512) NULL,
    created_at DATETIME NOT NULL,
    resolved_at DATETIME NULL,
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users(id),
    CONSTRAINT fk_reports_target FOREIGN KEY (target_user_id) REFERENCES users(id)
);
CREATE INDEX idx_reports_resolved ON reports(resolved_at, id);
CREATE INDEX idx_reports_reporter_message ON reports(reporter_id, message_id);
