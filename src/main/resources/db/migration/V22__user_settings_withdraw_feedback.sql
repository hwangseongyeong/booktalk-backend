-- 내정보: 알림 켬/끔, 회원탈퇴(익명화 시각), 피드백 보내기
ALTER TABLE users
    ADD COLUMN notification_enabled BOOLEAN NOT NULL DEFAULT TRUE AFTER suspended,
    ADD COLUMN withdrawn_at DATETIME NULL AFTER notification_enabled;

CREATE TABLE feedbacks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    content VARCHAR(2000) NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_feedbacks_user FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE INDEX idx_feedbacks_created ON feedbacks(created_at);
