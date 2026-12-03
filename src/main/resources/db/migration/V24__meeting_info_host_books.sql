-- 북메이트 모임 정보(북메이트.svg 시안): 모임 소개, 종료일, 함께 읽은 책 이력.
ALTER TABLE meetings
    ADD COLUMN description VARCHAR(500) NULL,  -- 모임 소개(모임장이 수정)
    ADD COLUMN closed_at   DATETIME     NULL;  -- 모임을 끝낸 시각

-- 모임이 함께 읽은 책 이력. 다음 책을 정하면 지금 책을 끝내고(ended_at) 새 책을 시작한다.
CREATE TABLE meeting_books (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    meeting_id BIGINT   NOT NULL,
    book_id    BIGINT   NOT NULL,
    started_at DATETIME NOT NULL,
    ended_at   DATETIME NULL,
    CONSTRAINT fk_meeting_books_meeting FOREIGN KEY (meeting_id) REFERENCES meetings(id),
    CONSTRAINT fk_meeting_books_book FOREIGN KEY (book_id) REFERENCES books(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE INDEX idx_meeting_books_meeting ON meeting_books(meeting_id);

-- 기존 모임은 지금 책을 첫 이력으로 채운다.
INSERT INTO meeting_books (meeting_id, book_id, started_at, ended_at)
SELECT id, book_id, created_at, NULL FROM meetings;
