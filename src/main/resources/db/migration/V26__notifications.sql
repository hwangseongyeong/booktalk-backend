-- 알림: 함께 북톡(모임 채팅)에 다른 사람이 메시지를 올리면 모임 멤버에게 알림을 남긴다.
-- 모임 이름·보낸 사람 닉네임·내용은 알림 시점 스냅샷으로 저장한다(나중에 바뀌어도 알림은 그대로).
CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(30) NOT NULL,
    meeting_id BIGINT NULL,
    message_id BIGINT NULL,
    meeting_name VARCHAR(100) NULL,
    actor_nickname VARCHAR(50) NULL,
    content VARCHAR(1000) NULL,
    created_at DATETIME NOT NULL,
    read_at DATETIME NULL,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE INDEX idx_notifications_user_id ON notifications(user_id, id);
CREATE INDEX idx_notifications_user_unread ON notifications(user_id, read_at);
CREATE INDEX idx_notifications_message ON notifications(message_id);
