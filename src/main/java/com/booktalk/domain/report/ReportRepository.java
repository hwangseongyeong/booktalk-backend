package com.booktalk.domain.report;

import com.booktalk.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

	boolean existsByReporterAndMessageId(User reporter, Long messageId);

	boolean existsByReporterAndTargetUserAndMessageIdIsNullAndResolvedAtIsNull(User reporter, User targetUser);

	@EntityGraph(attributePaths = {"reporter", "targetUser"})
	Page<Report> findByResolvedAtIsNull(Pageable pageable);

	@EntityGraph(attributePaths = {"reporter", "targetUser"})
	Page<Report> findAllBy(Pageable pageable);
}
