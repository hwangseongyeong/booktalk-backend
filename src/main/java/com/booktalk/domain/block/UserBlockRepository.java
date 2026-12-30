package com.booktalk.domain.block;

import com.booktalk.domain.user.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface UserBlockRepository extends JpaRepository<UserBlock, Long> {

	boolean existsByBlockerAndBlocked(User blocker, User blocked);

	@EntityGraph(attributePaths = "blocked")
	List<UserBlock> findByBlockerOrderByIdDesc(User blocker);

	/** 내가 차단한 사용자 id(채팅 목록 거르기용). */
	@Query("select b.blocked.id from UserBlock b where b.blocker.id = :blockerId")
	Set<Long> findBlockedIds(@Param("blockerId") Long blockerId);

	/** 이 사용자를 차단한 사람들의 id(알림 거르기용). */
	@Query("select b.blocker.id from UserBlock b where b.blocked.id = :blockedId")
	Set<Long> findBlockerIds(@Param("blockedId") Long blockedId);

	@Modifying
	@Query("delete from UserBlock b where b.blocker.id = :blockerId and b.blocked.id = :blockedId")
	int deleteByIds(@Param("blockerId") Long blockerId, @Param("blockedId") Long blockedId);

	/** 회원탈퇴: 내가 한 차단과 나를 향한 차단을 모두 지운다. */
	@Modifying
	@Query("delete from UserBlock b where b.blocker = :user or b.blocked = :user")
	int deleteByUser(@Param("user") User user);
}
