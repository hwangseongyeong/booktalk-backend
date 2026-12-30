package com.booktalk.domain.block;

import com.booktalk.domain.block.dto.BlockedUserResponse;
import com.booktalk.domain.notification.NotificationRepository;
import com.booktalk.domain.user.User;
import com.booktalk.domain.user.UserRepository;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserBlockService {

	private final UserBlockRepository userBlockRepository;
	private final UserRepository userRepository;
	private final NotificationRepository notificationRepository;
	private final CurrentUserResolver currentUserResolver;

	public List<BlockedUserResponse> list() {
		return userBlockRepository.findByBlockerOrderByIdDesc(currentUserResolver.getCurrentUser()).stream()
				.map(BlockedUserResponse::from)
				.toList();
	}

	/** 차단. 그 사람 메시지로 이미 받은 알림도 지운다. 이미 차단한 사용자면 그대로 성공 처리한다(연타·중복 요청). */
	@Transactional
	public void block(Long userId) {
		User me = currentUserResolver.getCurrentUser();
		if (me.getId().equals(userId)) {
			throw new IllegalArgumentException("나를 차단할 수는 없어요.");
		}
		User target = userRepository.findById(userId)
				.orElseThrow(() -> new IllegalArgumentException("존재하지 않는 사용자입니다."));
		if (!userBlockRepository.existsByBlockerAndBlocked(me, target)) {
			userBlockRepository.save(new UserBlock(me, target));
			notificationRepository.deleteBySender(me.getId(), userId);
		}
	}

	@Transactional
	public void unblock(Long userId) {
		userBlockRepository.deleteByIds(currentUserResolver.getCurrentUser().getId(), userId);
	}
}
