package com.booktalk.domain.booknote.dto;

/**
 * 혼자 기록 수정 요청(PATCH). 보낸 필드만 바꾼다.
 * - content: null이면 그대로, 빈 문자열이면 글 삭제, 그 외에는 교체
 * - imageUrl: 값이 있으면 사진 교체
 * - removeImage: true면 사진 삭제(imageUrl보다 우선하지 않음 — imageUrl이 있으면 교체)
 * - bookId: 값이 있으면 책 변경
 * 수정 후에도 사진과 글 중 하나 이상은 남아 있어야 한다(서비스에서 검증).
 */
public record BookNoteUpdateRequest(
        String content,
        String imageUrl,
        Boolean removeImage,
        Long bookId
) {
}
