package com.booktalk.domain.readingrecord;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.book.spine.SpineAssetService;
import com.booktalk.domain.readingrecord.dto.ReadingRecordResponse;
import com.booktalk.domain.readingrecord.dto.ReadingRecordStartRequest;
import com.booktalk.domain.user.User;
import com.booktalk.global.security.CurrentUserResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 검색 화면의 '읽기 시작'(POST /reading-records)이 이미 있는 기록을 어떻게 다루는지 검증.
 * 담아둔 책(WISHLIST)은 새로 만들지 않고 읽는 중으로 전환하고, 읽는 중·완독이면 거절한다.
 */
@ExtendWith(MockitoExtension.class)
class ReadingRecordServiceTest {

	@Mock
	private ReadingRecordRepository readingRecordRepository;
	@Mock
	private BookRepository bookRepository;
	@Mock
	private CurrentUserResolver currentUserResolver;
	@Mock
	private SpineAssetService spineAssetService;

	@InjectMocks
	private ReadingRecordService readingRecordService;

	private User user;
	private Book book;

	@BeforeEach
	void setUp() {
		user = User.builder().nickname("독자").oauthProvider("KAKAO").providerId("p1").build();
		ReflectionTestUtils.setField(user, "id", 1L);
		book = Book.builder().title("테스트 책").build();
		ReflectionTestUtils.setField(book, "id", 100L);
		ReflectionTestUtils.setField(book, "primaryColor", "#123456");

		given(currentUserResolver.getCurrentUser()).willReturn(user);
		given(bookRepository.findById(100L)).willReturn(Optional.of(book));
	}

	private ReadingRecord existing(ReadingRecord.ReadingStatus status) {
		ReadingRecord record = ReadingRecord.builder().user(user).book(book).status(status).build();
		given(readingRecordRepository.findFirstByUserAndBookOrderByIdDesc(user, book)).willReturn(Optional.of(record));
		return record;
	}

	@Test
	@DisplayName("담아둔 책을 읽기 시작하면 기존 기록을 읽는 중으로 전환한다(새 기록 생성 안 함)")
	void wishlist_book_is_converted_to_reading() {
		ReadingRecord record = existing(ReadingRecord.ReadingStatus.WISHLIST);

		ReadingRecordResponse response = readingRecordService.start(new ReadingRecordStartRequest(100L, null));

		assertThat(record.getStatus()).isEqualTo(ReadingRecord.ReadingStatus.READING);
		assertThat(record.getStartDate()).isEqualTo(LocalDate.now());
		assertThat(response.status()).isEqualTo("READING");
		verify(readingRecordRepository, never()).save(any());
	}

	@Test
	@DisplayName("이미 읽는 중인 책은 거절한다")
	void reading_book_is_rejected() {
		existing(ReadingRecord.ReadingStatus.READING);

		assertThatThrownBy(() -> readingRecordService.start(new ReadingRecordStartRequest(100L, null)))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("이미 읽고 있는 책이에요.");
	}

	@Test
	@DisplayName("이미 완독한 책은 거절한다")
	void completed_book_is_rejected() {
		existing(ReadingRecord.ReadingStatus.COMPLETED);

		assertThatThrownBy(() -> readingRecordService.start(new ReadingRecordStartRequest(100L, null)))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("이미 완독한 책이에요.");
	}

	@Test
	@DisplayName("기록이 없으면 새로 읽는 중 기록을 만든다")
	void new_book_creates_reading_record() {
		given(readingRecordRepository.findFirstByUserAndBookOrderByIdDesc(user, book)).willReturn(Optional.empty());
		given(readingRecordRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

		ReadingRecordResponse response = readingRecordService.start(new ReadingRecordStartRequest(100L, null));

		assertThat(response.status()).isEqualTo("READING");
		verify(readingRecordRepository).save(any());
	}
}
