package com.booktalk.domain.book;

import com.booktalk.domain.book.external.Yes24BookClient;
import com.booktalk.domain.book.external.Yes24BookDetail;
import com.booktalk.domain.book.spine.SpineAssetService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BookYes24RefreshServiceTest {

	@Mock private BookRepository bookRepository;
	@Mock private Yes24BookClient yes24BookClient;
	@Mock private SpineAssetService spineAssetService;
	@InjectMocks private BookYes24RefreshService service;

	private Book book(Long id, String isbn, String title) {
		Book b = Book.builder().isbn(isbn).title(title).author("카카오 저자").publisher("카카오 출판")
				.coverImageUrl("https://kakao/cover.jpg").build();
		ReflectionTestUtils.setField(b, "id", id);
		ReflectionTestUtils.setField(b, "primaryColor", "#111111");
		return b;
	}

	@Test
	@DisplayName("예스24 상세로 제목·저자·출판사·표지 등을 덮어쓰고, 표지가 바뀌면 책등 색을 다시 뽑는다. ISBN 없거나 예스24에 없으면 건너뛴다")
	void refreshAll() {
		Book found = book(1L, "9788936434120", "옛 제목");
		Book noIsbn = book(2L, null, "ISBN 없음");
		Book missing = book(3L, "9790000000000", "예스24 없음");
		given(yes24BookClient.isEnabled()).willReturn(true);
		given(bookRepository.findAll()).willReturn(List.of(found, noIsbn, missing));
		given(yes24BookClient.findByIsbn13("9788936434120")).willReturn(Optional.of(new Yes24BookDetail(
				"소설", "https://yes24/side", "https://yes24/link", 216,
				"소년이 온다", "한강", "창비", "https://yes24/cover")));
		given(yes24BookClient.findByIsbn13("9790000000000")).willReturn(Optional.empty());

		var result = service.refreshAll();

		assertThat(result.total()).isEqualTo(3);
		assertThat(result.updated()).isEqualTo(1);
		assertThat(result.skipped()).extracting(BookYes24RefreshService.Skipped::reason)
				.containsExactly("ISBN13 없음", "예스24에 없음");
		assertThat(found.getTitle()).isEqualTo("소년이 온다");
		assertThat(found.getAuthor()).isEqualTo("한강");
		assertThat(found.getPublisher()).isEqualTo("창비");
		assertThat(found.getCoverImageUrl()).isEqualTo("https://yes24/cover");
		assertThat(found.getCategory()).isEqualTo("소설");
		assertThat(found.getSideCoverUrl()).isEqualTo("https://yes24/side");
		assertThat(found.getPageCount()).isEqualTo(216);
		assertThat(found.getPrimaryColor()).isNull();
		verify(spineAssetService).generateAndAttach(found);
		verify(bookRepository).save(found);
		assertThat(noIsbn.getTitle()).isEqualTo("ISBN 없음");
	}

	@Test
	@DisplayName("ISBN 문자열에서 ISBN13만 뽑는다(카카오 'ISBN10 ISBN13' 형식 포함)")
	void extractIsbn13() {
		assertThat(BookYes24RefreshService.extractIsbn13("8936434128 9788936434120")).isEqualTo("9788936434120");
		assertThat(BookYes24RefreshService.extractIsbn13("978-89-364-3412-0")).isEqualTo("9788936434120");
		assertThat(BookYes24RefreshService.extractIsbn13("8936434128")).isNull();
		assertThat(BookYes24RefreshService.extractIsbn13(null)).isNull();
	}
}
