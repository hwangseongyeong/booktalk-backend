package com.booktalk.domain.readingrecord;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReadingRecordRepository extends JpaRepository<ReadingRecord, Long> {

    boolean existsByUserAndBook(User user, Book book);

    Optional<ReadingRecord> findFirstByUserAndBookOrderByIdDesc(User user, Book book);

    List<ReadingRecord> findByUserOrderByIdDesc(User user);

    List<ReadingRecord> findByUserAndStatusOrderByIdDesc(User user, ReadingRecord.ReadingStatus status);

    // 월별 서재 집계용: 특정 사용자가 특정 기간 안에 완독한 기록
    List<ReadingRecord> findByUserAndStatusAndEndDateBetweenOrderByEndDateAsc(
            User user, ReadingRecord.ReadingStatus status, LocalDate from, LocalDate to);

    // 어드민 지표
    long countByStatus(ReadingRecord.ReadingStatus status);

    long countByUser(User user);

    // 회원탈퇴: 개인 독서 기록(담아둔 책·독서중·완독) 전부 삭제
    void deleteByUser(User user);
}
