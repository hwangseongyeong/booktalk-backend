package com.booktalk.domain.meeting;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

	List<Meeting> findByVisibilityOrderByIdDesc(Meeting.Visibility visibility);

	List<Meeting> findByVisibilityAndStatusOrderByIdDesc(Meeting.Visibility visibility, Meeting.MeetingStatus status);

	Optional<Meeting> findByInviteToken(String inviteToken);

	/** 쓰기 경합 방지용 행 잠금 조회(다음 책 정하기·모임장 넘기기·끝내기를 연타해도 한 번만 반영). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Meeting m where m.id = :id")
	Optional<Meeting> findByIdForUpdate(@Param("id") Long id);

	// 어드민 지표
	long countByStatus(Meeting.MeetingStatus status);
}
