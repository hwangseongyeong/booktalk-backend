package com.booktalk.domain.book;

import com.booktalk.domain.book.dto.BookRegisterRequest;
import com.booktalk.domain.book.dto.BookResponse;
import com.booktalk.domain.book.dto.BookSearchResultResponse;
import com.booktalk.domain.book.external.ExternalBookInfo;
import com.booktalk.domain.book.external.KakaoBookClient;
import com.booktalk.domain.book.external.Yes24BookClient;
import com.booktalk.domain.book.spine.SpineAssetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookService {

    private static final int EXTERNAL_SEARCH_MAX_RESULTS = 10;
    private static final String EXTERNAL_SOURCE_YES24 = "YES24";
    private static final String EXTERNAL_SOURCE_KAKAO = "KAKAO";

    private final BookRepository bookRepository;
    private final KakaoBookClient kakaoBookClient;
    private final Yes24BookClient yes24BookClient;
    private final SpineAssetService spineAssetService;

    /**
     * 도서 등록. ISBN이 이미 등록되어 있으면 새로 만들지 않고 기존 책을 반환한다(중복 등록 방지).
     * 카카오 검색 결과를 등록할 때도 이 API를 그대로 사용한다.
     * 책등 SVG는 등록 시점이 아니라 사용자가 처음 읽기 시작할 때(독서 기록 생성) 생성된다.
     */
    @Transactional
    public BookResponse register(BookRegisterRequest request) {
        if (request.isbn() != null && !request.isbn().isBlank()) {
            var existing = bookRepository.findByIsbn(request.isbn());
            if (existing.isPresent()) {
                return BookResponse.from(existing.get());
            }
        }

        Book book = Book.builder()
                .isbn(blankToNull(request.isbn()))
                .title(request.title())
                .author(request.author())
                .publisher(request.publisher())
                .coverImageUrl(request.coverImageUrl())
                .pageCount(request.pageCount())
                .build();

        // 카테고리·책등 이미지·링크·쪽수는 예스24 상품 상세로 보강한다(검색 결과엔 없음). 실패해도 등록은 진행.
        yes24BookClient.findByIsbn13(book.getIsbn())
                .ifPresent(d -> book.applyYes24Detail(d.category(), d.sideCoverUrl(), d.link(), d.pageCount()));

        bookRepository.save(book);

        return BookResponse.from(book);
    }

    /**
     * 도서 검색. 로컬 DB(이미 등록된 책) 결과를 먼저 보여주고, 검색어가 있으면 예스24 검색 결과를 이어붙인다.
     * 예스24 키가 없거나 호출이 실패하거나 결과가 0건이면 카카오 책 검색으로 대체한다.
     * 외부 결과 중 이미 로컬에 등록된(ISBN 동일) 책은 중복으로 보여주지 않는다.
     * 외부 API가 모두 실패해도 로컬 검색 결과는 그대로 반환된다.
     */
    public List<BookSearchResultResponse> search(String query) {
        List<Book> localBooks = (query == null || query.isBlank())
                ? bookRepository.findAll()
                : bookRepository.findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCase(query, query);

        List<BookSearchResultResponse> results = new ArrayList<>(
                localBooks.stream().map(BookSearchResultResponse::fromLocal).toList()
        );

        if (query != null && !query.isBlank()) {
            Set<String> localIsbns = new HashSet<>();
            for (Book book : localBooks) {
                if (book.getIsbn() != null) {
                    localIsbns.add(book.getIsbn());
                }
            }

            String source = EXTERNAL_SOURCE_YES24;
            List<ExternalBookInfo> external = yes24BookClient.search(query, EXTERNAL_SEARCH_MAX_RESULTS).orElse(null);
            // 예스24가 실패했거나(null) 결과가 없으면 카카오로 한 번 더 찾는다(절판·독립출판 등 예스24에 없는 책).
            if (external == null || external.isEmpty()) {
                source = EXTERNAL_SOURCE_KAKAO;
                external = kakaoBookClient.search(query, EXTERNAL_SEARCH_MAX_RESULTS);
            }
            for (ExternalBookInfo info : external) {
                if (info.isbn() != null && localIsbns.contains(info.isbn())) {
                    continue;
                }
                results.add(BookSearchResultResponse.fromExternal(source, info));
            }
        }

        return results;
    }

    public BookResponse getById(Long id) {
        return bookRepository.findById(id)
                .map(BookResponse::from)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 책입니다. id=" + id));
    }

    /** 책등 SVG를 실시간 렌더해 반환한다(저장 없음). 색이 아직 없으면 폴백 팔레트로 그린다. */
    public String renderSpineSvg(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 책입니다. id=" + id));
        return spineAssetService.renderSvg(book);
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
