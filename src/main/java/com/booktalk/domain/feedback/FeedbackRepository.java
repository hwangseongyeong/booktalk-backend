package com.booktalk.domain.feedback;

import com.booktalk.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

	@EntityGraph(attributePaths = "user")
	Page<Feedback> findAllBy(Pageable pageable);

	/** 회원탈퇴: 내가 보낸 피드백 전부 삭제. */
	@Modifying
	@Query("delete from Feedback f where f.user = :user")
	int deleteByUser(@Param("user") User user);
}
