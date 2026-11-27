package com.booktalk.domain.book;

import com.booktalk.domain.book.external.Yes24BookClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 예스24 연동 이전에 등록된 책의 카테고리·책등 이미지 등을 일괄 보강한다(유지보수용).
 *
 * 예스24 한도(초당 5회)를 넘지 않도록 호출 사이에 간격을 둔다.
 * 외부 호출이 길어질 수 있어 전체를 하나의 트랜잭션으로 묶지 않고 한 권씩 저장한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookCategoryBackfillService {

    private static final long CALL_INTERVAL_MS = 250;

    private final BookRepository bookRepository;
    private final Yes24BookClient yes24BookClient;

    public BackfillResult backfill() {
        if (!yes24BookClient.isEnabled()) {
            throw new IllegalStateException("예스24 API 키가 설정되지 않았습니다(yes24.api-key).");
        }
        List<Book> targets = bookRepository.findByCategoryIsNullAndIsbnIsNotNull();
        int filled = 0;
        int notFound = 0;

        for (Book book : targets) {
            var detail = yes24BookClient.findByIsbn13(book.getIsbn());
            if (detail.isPresent() && detail.get().category() != null) {
                var d = detail.get();
                book.applyYes24Detail(d.category(), d.sideCoverUrl(), d.link(), d.pageCount());
                bookRepository.save(book);
                filled++;
            } else {
                notFound++;
            }
            sleepQuietly();
        }

        log.info("도서 카테고리 보강 완료: total={}, filled={}, notFound={}", targets.size(), filled, notFound);
        return new BackfillResult(targets.size(), filled, notFound);
    }

    private void sleepQuietly() {
        try {
            Thread.sleep(CALL_INTERVAL_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public record BackfillResult(int total, int filled, int notFound) {
    }
}
