-- 함께 북톡 '다음 책 정하기'(모임장). 모임 책을 바꾸면 채팅에 시스템 메시지를 남긴다.
-- message_type: TEXT(일반 메시지) | BOOK_CHANGE(다음 책 정함). 책 제목은 당시 값을 스냅샷으로 남긴다.
ALTER TABLE meeting_chat_messages
    ADD COLUMN message_type    VARCHAR(20)  NOT NULL DEFAULT 'TEXT',
    ADD COLUMN prev_book_title VARCHAR(255) NULL,
    ADD COLUMN next_book_title VARCHAR(255) NULL;
