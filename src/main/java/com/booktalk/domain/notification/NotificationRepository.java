package com.booktalk.domain.notification;

import com.booktalk.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	/** 최근 알림(최신순, 최대 50개). */
	List<Notification> findTop50ByUserOrderByIdDesc(User user);

	long countByUserAndReadAtIsNull(User user);

	Optional<Notification> findByIdAndUser(Long id, User user);

	@Modifying(clearAutomatically = true)
	@Query("update Notification n set n.readAt = :now where n.user = :user and n.readAt is null")
	int markAllRead(@Param("user") User user, @Param("now") LocalDateTime now);

	@Modifying(clearAutomatically = true)
	@Query("update Notification n set n.readAt = :now "
			+ "where n.user = :user and n.meetingId = :meetingId and n.readAt is null")
	int markMeetingRead(@Param("user") User user, @Param("meetingId") Long meetingId, @Param("now") LocalDateTime now);

	/** 회원탈퇴: 내가 받은 알림 전부 삭제. */
	@Modifying
	@Query("delete from Notification n where n.user = :user")
	int deleteByUser(@Param("user") User user);

	@Modifying
	@Query("delete from Notification n where n.messageId = :messageId")
	int deleteByMessageId(@Param("messageId") Long messageId);

	/** 차단: 그 사람이 보낸 메시지로 이미 받은 알림을 지운다. */
	@Modifying
	@Query("delete from Notification n where n.user.id = :userId and n.messageId in "
			+ "(select m.id from MeetingChatMessage m where m.user.id = :senderId)")
	int deleteBySender(@Param("userId") Long userId, @Param("senderId") Long senderId);
}
