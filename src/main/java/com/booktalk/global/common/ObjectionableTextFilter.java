package com.booktalk.global.common;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 다른 사람에게 보이는 글(모임 채팅·모임 이름/소개·닉네임)의 금칙어 검사.
 * 스토어 심사 지침 1.2(부적절한 콘텐츠를 거르는 수단) 대응. 여기서 못 거른 글은 신고·차단으로 처리한다.
 *
 * 책 이야기를 막지 않는 것이 우선이라 뜻이 분명한 욕설·비하·음란 광고만 넣는다.
 * 띄어쓰기는 무시하지 않는다("다시 발견", "몇 시 발 기차"가 걸린다). 글자 사이 기호·숫자("시.발", "시1발")만 건너뛴다.
 */
public final class ObjectionableTextFilter {

	private static final String MESSAGE = "부적절한 표현이 들어 있어요. 표현을 바꿔 다시 시도해주세요.";

	/** 글자 사이에 끼워 넣은 기호·숫자(최대 3개). 공백은 넣지 않는다. */
	private static final String GAP = "[^가-힣ㄱ-ㅎㅏ-ㅣa-z\\s]{0,3}";
	/** 앞 글자가 한글이면 다른 단어의 일부로 본다(예: 다+시발+견, 솜+씨발+휘). */
	private static final String WORD_START = "(?<![가-힣])";

	private static final List<Pattern> PATTERNS = List.of(
			// 숫자 뒤는 출발 시각("10시발 열차"), 뒤 글자는 시발점·시발역·시발자동차 등 정상 단어
			compile("(?<![가-힣0-9])" + spread("시발") + "(?!\\s?(점|역|지|차|자동차|택시|열차|노선))"),
			compile("(?:" + WORD_START + "|(?<=[아야]))" + spread("씨발")),
			// 병신년(丙申年)은 역사책에 나온다
			compile(spread("병신") + "(?!년|\\s?\\(|丙)"),
			compile(spread("개새끼")),
			compile("좆"),
			compile("씹(새|년|창|할)"),
			compile(WORD_START + "(느금마|니애미|느개비|엠창)"),
			compile("한남충|김치녀"),
			compile("(?<![ㄱ-ㅎ])(ㅅㅂ|ㅂㅅ|ㅅㅂㅅㄲ|ㄱㅅㄲ)(?![ㄱ-ㅎ])"),
			compile("섹파|조건만남(?!았|은|고|기)"),
			compile(WORD_START + "야동(?!초|중|고)"),
			compile("(?<![a-z])(mother)?fuck"),
			compile("(?<![a-z])(faggot|nigger)")
	);

	private ObjectionableTextFilter() {
	}

	/** 금칙어가 있으면 IllegalArgumentException(400). null은 통과한다. */
	public static void check(String... texts) {
		for (String text : texts) {
			if (contains(text)) {
				throw new IllegalArgumentException(MESSAGE);
			}
		}
	}

	static boolean contains(String text) {
		if (text == null || text.isBlank()) {
			return false;
		}
		// macOS 등에서 자모가 분리된 채 들어온 한글을 합친다
		String normalized = Normalizer.normalize(text, Normalizer.Form.NFC);
		return PATTERNS.stream().anyMatch(p -> p.matcher(normalized).find());
	}

	private static String spread(String word) {
		return String.join(GAP, word.split(""));
	}

	private static Pattern compile(String regex) {
		return Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
	}
}
