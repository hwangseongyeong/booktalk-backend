package com.booktalk.domain.book.external;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 예스24 Open API(apis.yes24.com) 연동.
 * - search: 책 검색(상품 검색, 국내도서·인기도순). 카카오 대신 기본 검색 공급자로 쓴다.
 * - findByIsbn13: 책 등록 시 상품 상세로 카테고리·책등 이미지·링크·쪽수를 보강한다.
 *
 * 한도: 키당 초당 5회, 일 5,000회. 일괄 보강 시 호출 간격을 둔다.
 * 키가 없거나 호출이 실패해도 예외를 던지지 않고 empty를 반환해 책 등록은 항상 성공하게 한다.
 */
@Slf4j
@Component
public class Yes24BookClient {

    private static final String BASE_URL = "https://apis.yes24.com";
    /** 실제 ISBN13만 통과(세트 상품은 ISBN이 없고, 문구·다이어리는 880… 바코드라 걸러진다). */
    private static final Pattern ISBN13 = Pattern.compile("97[89]\\d{10}");
    /** 저자 표기 끝의 역할 표시(예: '한강 저', '홍길동 지음') */
    private static final Pattern AUTHOR_ROLE_SUFFIX = Pattern.compile("\\s*(저|지음|글|저자)$");

    private final Yes24Properties properties;
    private final RestClient restClient;

    public Yes24BookClient(Yes24Properties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2_000);
        factory.setReadTimeout(3_000);
        this.restClient = RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(factory)
                .build();
    }

    public boolean isEnabled() {
        return properties.apiKey() != null && !properties.apiKey().isBlank();
    }

    /**
     * 책 검색. 국내도서만, 예스24 기본 정렬(인기도순)으로 조회한다.
     * 실패하거나 키가 없으면 Optional.empty() — 호출 측에서 다른 공급자로 대체할 수 있게 한다.
     * 결과가 0건이면 Optional.of(빈 목록).
     */
    public Optional<List<ExternalBookInfo>> search(String query, int size) {
        if (!isEnabled() || query == null || query.isBlank()) {
            return Optional.empty();
        }
        try {
            Yes24Response response = restClient.get()
                    .uri(uri -> uri.path("/v1/goods/itemList")
                            .queryParam("query", query)
                            .queryParam("category", "BOOK")
                            // 세트·비도서·성인물을 거르고 나면 줄어드므로 넉넉히 받는다
                            .queryParam("pageSize", size * 2)
                            .build())
                    .header("X-Api-Key", properties.apiKey())
                    .retrieve()
                    .body(Yes24Response.class);

            if (response == null || response.data() == null || response.data().items() == null) {
                return Optional.of(List.of());
            }
            return Optional.of(response.data().items().stream()
                    .filter(i -> i.isbn13() != null && ISBN13.matcher(i.isbn13()).matches())
                    .filter(i -> !"Y".equalsIgnoreCase(i.adultYn()))
                    .limit(size)
                    .map(i -> new ExternalBookInfo(i.isbn13(), i.title(), cleanAuthor(i.author()),
                            blankToNull(i.publisher()), blankToNull(i.cover()), blankToNull(i.link())))
                    .toList());
        } catch (RestClientResponseException e) {
            // 검색 결과 없음은 404(SEARCH_001)로 올 수 있다
            if (e.getStatusCode().value() == 404) {
                return Optional.of(List.of());
            }
            log.warn("예스24 검색 실패 (status={})", e.getStatusCode().value());
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("예스24 검색 실패: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * '헤르만 헤세 저/전영애 역' → '헤르만 헤세'. 역자 등은 떼고 첫 번째(저자)만 남긴다.
     * '오다 에이치로 글, 그림'처럼 역할을 쉼표로 이어 쓴 경우도 첫 항목만 남긴다.
     */
    static String cleanAuthor(String author) {
        if (author == null || author.isBlank()) return null;
        String first = author.split("/")[0].split(",")[0].trim();
        String cleaned = AUTHOR_ROLE_SUFFIX.matcher(first).replaceAll("").trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    public Optional<Yes24BookDetail> findByIsbn13(String isbn13) {
        if (!isEnabled() || isbn13 == null || !isbn13.matches("\\d{13}")) {
            return Optional.empty();
        }
        try {
            Yes24Response response = restClient.get()
                    .uri(uri -> uri.path("/v1/goods/itemDetail")
                            .queryParam("searchType", "ISBN13")
                            .queryParam("query", isbn13)
                            .queryParam("detail", "Y") // 페이지 수는 상세 포함일 때만 내려온다
                            .build())
                    .header("X-Api-Key", properties.apiKey())
                    .retrieve()
                    .body(Yes24Response.class);

            if (response == null || response.data() == null || response.data().items() == null
                    || response.data().items().isEmpty()) {
                return Optional.empty();
            }
            Yes24Item item = response.data().items().get(0);
            Integer pages = (item.pages() != null && item.pages() > 0) ? item.pages() : null;
            return Optional.of(new Yes24BookDetail(
                    blankToNull(item.goodsSortNm()), blankToNull(item.sideCover()), blankToNull(item.link()), pages,
                    blankToNull(item.title()), cleanAuthor(item.author()), blankToNull(item.publisher()),
                    blankToNull(item.cover())));
        } catch (RestClientResponseException e) {
            // 없는 책은 보통 200 + 빈 items로 오지만, 문서상 404(GOODS_001/002)도 올 수 있다 — 흔한 경우라 debug로만 남긴다.
            if (e.getStatusCode().value() == 404) {
                log.debug("예스24에 없는 ISBN: {}", isbn13);
            } else {
                log.warn("예스24 상품 조회 실패 (isbn={}, status={})", isbn13, e.getStatusCode().value());
            }
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("예스24 상품 조회 실패 (isbn={}): {}", isbn13, e.getMessage());
            return Optional.empty();
        }
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Yes24Response(Boolean success, Yes24Data data, String errorCode) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Yes24Data(List<Yes24Item> items) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Yes24Item(
            String isbn13,
            String title,
            String author,
            String publisher,
            String cover,
            String sideCover,
            String goodsSortNm,
            String adultYn,
            String link,
            Integer pages
    ) {
    }
}
