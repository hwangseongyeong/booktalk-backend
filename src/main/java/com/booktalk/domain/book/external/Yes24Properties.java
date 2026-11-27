package com.booktalk.domain.book.external;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 예스24 Open API 설정. apiKey가 비어 있으면 예스24 조회를 건너뛴다. */
@ConfigurationProperties(prefix = "yes24")
public record Yes24Properties(String apiKey) {
}
