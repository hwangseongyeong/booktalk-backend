package com.booktalk.global.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.text.Normalizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 금칙어 — 분명한 욕설은 막고, 같은 글자가 들어간 정상 문장은 통과시킨다. */
class ObjectionableTextFilterTest {

	@ParameterizedTest
	@ValueSource(strings = {
			"시발", "아 시발 뭐야", "시.발", "시1발", "씨발놈", "야씨발", "병신아", "병-신", "개새끼야", "좆같네", "씹새",
			"느금마", "한남충", "ㅅㅂ", "진짜 ㅂㅅ", "조건만남 문의", "야동 보내줌", "FUCK you", "motherfucker"})
	void blocks(String text) {
		assertThat(ObjectionableTextFilter.contains(text)).as(text).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"이 문장을 다시 발견했어요", "다시발견", "이야기의 시발점", "시발역에서 만나요", "10시발 열차", "몇 시 발 기차예요?",
			"솜씨발휘", "아저씨 발", "1896년 병신년에", "병신(丙申)년", "꼭꼭 씹어 읽는 문장", "발자취를 좇아", "보지 못했어요",
			"자지 않고 읽었어요", "이 분야동안", "조건만남았어요", "섹슈얼리티와 성의 역사", "강간 문화를 다룬 책", "창녀 소냐", "죽음의 수용소에서",
			"개 새 끼니", "시작 발표", "[[emoticon:07]]", "https://text42.app/community/1", "ㅋㅋㅋㅋ ㅠㅠ", ""})
	void allows(String text) {
		assertThat(ObjectionableTextFilter.contains(text)).as(text).isFalse();
	}

	@Test
	@DisplayName("자모가 분리된 한글도 막고, null은 통과한다")
	void normalizes_and_ignores_null() {
		assertThat(ObjectionableTextFilter.contains(Normalizer.normalize("병신", Normalizer.Form.NFD))).isTrue();
		assertThatCode(() -> ObjectionableTextFilter.check(null, "좋은 책")).doesNotThrowAnyException();
		assertThatThrownBy(() -> ObjectionableTextFilter.check("좋은 책", "병신"))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
