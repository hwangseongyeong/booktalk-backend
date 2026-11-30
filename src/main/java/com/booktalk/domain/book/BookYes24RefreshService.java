package com.booktalk.domain.book;

import com.booktalk.domain.book.external.Yes24BookClient;
import com.booktalk.domain.book.spine.SpineAssetService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 등록된 모든 책의 정보를 예스24 상품 상세로 덮어쓴다(관리자 일괄 갱신, 유지보수용).
 * 카카오 등에서 받아 둔 제목·저자·출판사·표지를 예스24 기준으로 통일하고 카테고리·책등 사진·링크·쪽수도 채운다.
 *
 * - ISBN13으로만 찾는다. ISBN이 없거나 예스24에 없는 책은 그대로 두고 결과에 남긴다.
 * - 다른 책이 이미 같은 ISBN13을 쓰고 있으면 ISBN은 바꾸지 않는다(유니크 제약).
 * - 표지가 바뀐 책은 책등 색을 새 표지에서 다시 뽑는다(실패해도 조회 시 기본 팔레트로 렌더).
 * - 예스24 한도(초당 5회)를 넘지 않게 간격을 두고, 한 권씩 저장한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookYes24RefreshService {

    private static final long CALL_INTERVAL_MS = 250;
    private static final Pattern ISBN13 = Pattern.compile("97[89]\\d{10}");

    private final BookRepository bookRepository;
    private final Yes24BookClient yes24BookClient;
    private final SpineAssetService spineAssetService;

    public RefreshResult refreshAll() {
        if (!yes24BookClient.isEnabled()) {
            throw new IllegalStateException("예스24 API 키가 설정되지 않았습니다(yes24.api-key).");
        }
        List<Book> books = bookRepository.findAll();
        int updated = 0;
        List<Skipped> skipped = new ArrayList<>();

        for (Book book : books) {
            String isbn13 = extractIsbn13(book.getIsbn());
            if (isbn13 == null) {
                skipped.add(new Skipped(book.getId(), book.getTitle(), book.getIsbn(), "ISBN13 없음"));
                continue;
            }
            var found = yes24BookClient.findByIsbn13(isbn13);
            sleepQuietly();
            if (found.isEmpty()) {
                skipped.add(new Skipped(book.getId(), book.getTitle(), book.getIsbn(), "예스24에 없음"));
                continue;
            }
            var d = found.get();

            // 다른 책이 이미 이 ISBN13을 쓰면 ISBN은 그대로 둔다.
            String newIsbn = isbn13.equals(book.getIsbn()) ? null
                    : bookRepository.findByIsbn(isbn13).filter(o -> !o.getId().equals(book.getId())).isPresent()
                    ? null : isbn13;

            boolean coverChanged = book.refreshFromYes24(newIsbn, truncate(d.title(), 255), truncate(d.author(), 255),
                    truncate(d.publisher(), 255), truncate(d.coverUrl(), 500), d.category(), d.sideCoverUrl(),
                    d.link(), d.pageCount());
            if (coverChanged) {
                try {
                    spineAssetService.generateAndAttach(book);
                } catch (RuntimeException e) {
                    log.warn("책등 색 재추출 실패 (bookId={}): {}", book.getId(), e.getMessage());
                }
            }
            bookRepository.save(book);
            updated++;
        }

        log.info("예스24 책 정보 일괄 갱신: total={}, updated={}, skipped={}", books.size(), updated, skipped.size());
        return new RefreshResult(books.size(), updated, skipped);
    }

    static String extractIsbn13(String isbn) {
        if (isbn == null) return null;
        Matcher m = ISBN13.matcher(isbn.replace("-", ""));
        return m.find() ? m.group() : null;
    }

    private static String truncate(String s, int max) {
        return (s == null || s.length() <= max) ? s : s.substring(0, max);
    }

    private void sleepQuietly() {
        try {
            Thread.sleep(CALL_INTERVAL_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public record Skipped(Long id, String title, String isbn, String reason) {
    }

    public record RefreshResult(int total, int updated, List<Skipped> skipped) {
    }
}
