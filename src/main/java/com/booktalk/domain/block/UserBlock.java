package com.booktalk.domain.block;

import com.booktalk.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 사용자 차단. blocker에게 blocked의 채팅 메시지·알림이 보이지 않는다(상대에게는 알리지 않는다). */
@Entity
@Table(name = "user_blocks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserBlock {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "blocker_id")
	private User blocker;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "blocked_id")
	private User blocked;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	public UserBlock(User blocker, User blocked) {
		this.blocker = blocker;
		this.blocked = blocked;
		this.createdAt = LocalDateTime.now();
	}
}
