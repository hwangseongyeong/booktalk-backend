package com.booktalk.domain.book;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {
	Optional<Book> findByIsbn(String isbn);

	// TODO: 알라딘 API 연동 전까지는 이미 등록된 책(로컬 DB) 안에서만 검색한다.
	List<Book> findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCase(String title, String author);

	/** 카테고리 보강 대상: ISBN이 있는데 아직 카테고리가 없는 책 */
	List<Book> findByCategoryIsNullAndIsbnIsNotNull();
}
