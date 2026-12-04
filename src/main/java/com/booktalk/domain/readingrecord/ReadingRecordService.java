package com.booktalk.domain.readingrecord;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.book.spine.SpineAssetService;
import com.booktalk.domain.readingrecord.dto.ReadingRecordCompleteRequest;
import com.booktalk.domain.readingrecord.dto.ReadingRecordResponse;
import com.booktalk.domain.readingrecord.dto.ReadingRecordStartRequest;
import com.booktalk.domain.user.User;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReadingRecordService {

    private final ReadingRecordRepository readingRecordRepository;
    private final BookRepository bookRepository;
    private final CurrentUserResolver currentUserResolver;
    private final SpineAssetService spineAssetService;

    @Transactional
    public ReadingRecordResponse start(ReadingRecordStartRequest request) {
        User user = currentUserResolver.getCurrentUser();
        Book book = bookRepository.findById(request.bookId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 책입니다. id=" + request.bookId()));

        // 같은 책 기록이 이미 있을 때: 담아둔 책(WISHLIST)이면 새로 만들지 않고 읽는 중으로 전환한다.
        // (검색 화면에서 담아둔 책을 다시 찾아 '읽기 시작'하면 중복 오류가 나던 문제)
        ReadingRecord existing = readingRecordRepository.findFirstByUserAndBookOrderByIdDesc(user, book).orElse(null);
        if (existing != null) {
            switch (existing.getStatus()) {
                case WISHLIST -> {
                    if (book.getPrimaryColor() == null) {
                        spineAssetService.attachColorsAsync(book.getId());
                    }
                    existing.startReading(request.startDate() != null ? request.startDate() : LocalDate.now());
                    return ReadingRecordResponse.from(existing);
                }
                case READING -> throw new IllegalStateException("이미 읽고 있는 책이에요.");
                case COMPLETED -> throw new IllegalStateException("이미 완독한 책이에요.");
            }
        }

        // 책등 색이 아직 없으면 비동기로 추출한다(표지 다운로드가 느려도 기록 생성/커넥션을 막지 않음).
        // 색상 추출은 책당 1회만 — 이미 있으면 건너뛴다. SVG는 조회 시 실시간 렌더(색 없으면 폴백).
        if (book.getPrimaryColor() == null) {
            spineAssetService.attachColorsAsync(book.getId());
        }

        ReadingRecord record = ReadingRecord.builder()
                .user(user)
                .book(book)
                .status(ReadingRecord.ReadingStatus.READING)
                .startDate(request.startDate() != null ? request.startDate() : LocalDate.now())
                .build();

        return ReadingRecordResponse.from(readingRecordRepository.save(record));
    }

    /** 읽고 싶은 책 담기. 아직 읽기 시작/완독하지 않은 상태(WISHLIST)로 등록한다. */
    @Transactional
    public ReadingRecordResponse addToWishlist(ReadingRecordStartRequest request) {
        User user = currentUserResolver.getCurrentUser();
        Book book = bookRepository.findById(request.bookId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 책입니다. id=" + request.bookId()));

        if (readingRecordRepository.existsByUserAndBook(user, book)) {
            throw new IllegalStateException("이미 담아두었거나 읽고 있는 책이에요.");
        }

        ReadingRecord record = ReadingRecord.builder()
                .user(user)
                .book(book)
                .status(ReadingRecord.ReadingStatus.WISHLIST)
                .build();

        return ReadingRecordResponse.from(readingRecordRepository.save(record));
    }

    /** 읽고 싶은 책(WISHLIST)을 읽기 시작(READING)으로 전환한다. */
    @Transactional
    public ReadingRecordResponse startReading(Long id) {
        ReadingRecord record = getOwnedRecord(id);

        if (record.getStatus() != ReadingRecord.ReadingStatus.WISHLIST) {
            throw new IllegalStateException("읽고 싶은 책만 읽기 시작할 수 있습니다.");
        }

        // 읽기 시작 시점에 책등 색이 없으면 비동기로 추출한다(외부 호출이 전환을 막지 않음).
        if (record.getBook().getPrimaryColor() == null) {
            spineAssetService.attachColorsAsync(record.getBook().getId());
        }

        record.startReading(LocalDate.now());
        return ReadingRecordResponse.from(record);
    }

    @Transactional
    public ReadingRecordResponse complete(Long id, ReadingRecordCompleteRequest request) {
        ReadingRecord record = getOwnedRecord(id);

        record.completeReading(
                request.endDate() != null ? request.endDate() : LocalDate.now(),
                request.rating(),
                request.oneLineNote(),
                request.emotions(),
                request.moods(),
                request.genres(),
                request.readAmount()
        );

        return ReadingRecordResponse.from(record);
    }

    /** 완독한 책을 읽는 중으로 되돌린다(실수로 완독 처리한 경우). 완독 기록만 가능하다. */
    @Transactional
    public ReadingRecordResponse reopen(Long id) {
        ReadingRecord record = getOwnedRecord(id);

        if (record.getStatus() != ReadingRecord.ReadingStatus.COMPLETED) {
            throw new IllegalStateException("완독한 책만 읽는 중으로 되돌릴 수 있습니다.");
        }

        record.reopen();
        return ReadingRecordResponse.from(record);
    }

    /**
     * 내 독서 기록을 삭제한다. 상태(담아둔·독서중·완독)와 상관없이 모두 삭제할 수 있다.
     * 완독 기록을 지우면 리뷰·북박스 통계에서도 빠진다.
     */
    @Transactional
    public void cancelReading(Long id) {
        ReadingRecord record = getOwnedRecord(id);
        readingRecordRepository.delete(record);
    }

    public List<ReadingRecordResponse> getMyRecords(String status) {
        User user = currentUserResolver.getCurrentUser();

        List<ReadingRecord> records = (status == null || status.isBlank())
                ? readingRecordRepository.findByUserOrderByIdDesc(user)
                : readingRecordRepository.findByUserAndStatusOrderByIdDesc(
                        user, ReadingRecord.ReadingStatus.valueOf(status.toUpperCase()));

        return records.stream().map(ReadingRecordResponse::from).toList();
    }

    private ReadingRecord getOwnedRecord(Long id) {
        User user = currentUserResolver.getCurrentUser();
        ReadingRecord record = readingRecordRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 독서 기록입니다. id=" + id));

        if (!record.getUser().getId().equals(user.getId())) {
            throw new IllegalStateException("본인의 독서 기록만 수정할 수 있습니다.");
        }

        return record;
    }
}
