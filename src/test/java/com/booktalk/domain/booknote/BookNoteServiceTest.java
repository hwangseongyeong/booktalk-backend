package com.booktalk.domain.booknote;

import com.booktalk.domain.book.Book;
import com.booktalk.domain.book.BookRepository;
import com.booktalk.domain.booknote.dto.BookNoteResponse;
import com.booktalk.domain.booknote.dto.BookNoteUpdateRequest;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

/**
 * 혼자 기록 수정(PATCH /book-notes/{id}) 검증.
 * 보낸 필드만 바꾸고, 수정 후에도 사진·글 중 하나는 남아야 하며, 본인 기록만 수정할 수 있다.
 */
@ExtendWith(MockitoExtension.class)
class BookNoteServiceTest {

	@Mock
	private BookNoteRepository bookNoteRepository;
	@Mock
	private BookRepository bookRepository;
	@Mock
	private CurrentUserResolver currentUserResolver;

	@InjectMocks
	private BookNoteService bookNoteService;

	private User user;
	private BookNote note;

	@BeforeEach
	void setUp() {
		user = User.builder().nickname("독자").oauthProvider("KAKAO").providerId("p1").build();
		ReflectionTestUtils.setField(user, "id", 1L);
		note = BookNote.builder().user(user).imageUrl("/api/v1/uploads/images/a.jpg").content("처음 글").build();
		ReflectionTestUtils.setField(note, "id", 10L);
		given(currentUserResolver.getCurrentUser()).willReturn(user);
	}

	private void ownNoteExists() {
		given(bookNoteRepository.findByIdAndUserAndDeletedFalse(10L, user)).willReturn(Optional.of(note));
	}

	@Test
	@DisplayName("글만 보내면 글만 바뀌고 사진은 그대로 남는다")
	void update_content_only() {
		ownNoteExists();

		BookNoteResponse response = bookNoteService.update(10L, new BookNoteUpdateRequest("  고친 글 ", null, null, null));

		assertThat(response.content()).isEqualTo("고친 글");
		assertThat(response.imageUrl()).isEqualTo("/api/v1/uploads/images/a.jpg");
	}

	@Test
	@DisplayName("removeImage=true면 사진만 지운다(글이 남아 있으면 허용)")
	void remove_image_keeps_content() {
		ownNoteExists();

		BookNoteResponse response = bookNoteService.update(10L, new BookNoteUpdateRequest(null, null, true, null));

		assertThat(response.imageUrl()).isNull();
		assertThat(response.content()).isEqualTo("처음 글");
	}

	@Test
	@DisplayName("새 imageUrl을 보내면 사진을 교체한다")
	void replace_image() {
		ownNoteExists();

		BookNoteResponse response = bookNoteService.update(10L, new BookNoteUpdateRequest(null, "/api/v1/uploads/images/b.jpg", null, null));

		assertThat(response.imageUrl()).isEqualTo("/api/v1/uploads/images/b.jpg");
	}

	@Test
	@DisplayName("사진을 지우고 글도 비우면 거절한다(작성과 같은 규칙)")
	void reject_when_nothing_left() {
		ownNoteExists();

		assertThatThrownBy(() -> bookNoteService.update(10L, new BookNoteUpdateRequest("   ", null, true, null)))
				.isInstanceOf(IllegalArgumentException.class);
		assertThat(note.getContent()).isEqualTo("처음 글");
		assertThat(note.getImageUrl()).isNotNull();
	}

	@Test
	@DisplayName("bookId를 보내면 책을 바꾼다")
	void change_book() {
		ownNoteExists();
		Book book = Book.builder().title("다른 책").build();
		ReflectionTestUtils.setField(book, "id", 100L);
		given(bookRepository.findById(100L)).willReturn(Optional.of(book));

		bookNoteService.update(10L, new BookNoteUpdateRequest(null, null, null, 100L));

		assertThat(note.getBook()).isSameAs(book);
	}

	@Test
	@DisplayName("본인 기록이 아니거나 삭제된 기록이면 수정할 수 없다")
	void reject_not_owned() {
		given(bookNoteRepository.findByIdAndUserAndDeletedFalse(99L, user)).willReturn(Optional.empty());

		assertThatThrownBy(() -> bookNoteService.update(99L, new BookNoteUpdateRequest("x", null, null, null)))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
