package com.booktalk.domain.book.external;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Yes24BookClientCleanAuthorTest {

	@Test
	void cleanAuthor() {
		assertThat(Yes24BookClient.cleanAuthor("헤르만 헤세 저/전영애 역")).isEqualTo("헤르만 헤세");
		assertThat(Yes24BookClient.cleanAuthor("오다 에이치로 글, 그림")).isEqualTo("오다 에이치로");
		assertThat(Yes24BookClient.cleanAuthor("한강 지음")).isEqualTo("한강");
		assertThat(Yes24BookClient.cleanAuthor(" ")).isNull();
	}
}
