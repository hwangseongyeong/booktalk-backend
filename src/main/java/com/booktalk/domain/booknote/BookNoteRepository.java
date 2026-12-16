package com.booktalk.domain.booknote;

import com.booktalk.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookNoteRepository extends JpaRepository<BookNote, Long> {

    // 사용자 피드: soft-delete된 기록은 숨긴다.
    List<BookNote> findByUserAndDeletedFalseOrderByIdDesc(User user);

    // 단건 조회: 본인 소유 + soft-delete 아닌 것만.
    Optional<BookNote> findByIdAndUserAndDeletedFalse(Long id, User user);

    long countByUser(User user);

    // 회원탈퇴: soft-delete된 것까지 포함한 본인 기록 전부(첨부 이미지 정리용)
    List<BookNote> findByUser(User user);

    // 어드민 모더레이션: 삭제되지 않은 전체 기록(최신순).
    Page<BookNote> findByDeletedFalseOrderByIdDesc(Pageable pageable);
}
