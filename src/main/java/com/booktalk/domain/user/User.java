package com.booktalk.domain.user;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// 소셜 제공자에 따라 이메일 제공 동의가 없을 수 있어 nullable로 둔다 (예: 카카오 비즈 미인증 앱)
	private String email;

	@Column(nullable = false)
	private String nickname;

	private String profileImageUrl;

	// 온보딩에서 고른 프로필 색 (#RRGGBB). 사진 업로드 지원 전까지 아바타 배경으로 쓴다.
	private String profileColor;

	// 로그인 후 온보딩(닉네임/프로필/친구초대)을 마쳤는지. false면 프런트가 온보딩 화면으로 보낸다.
	@Column(nullable = false)
	private boolean onboardingCompleted;

	// 역할(일반/운영자). 어드민 API 접근 권한의 기준. 기본값 USER.
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private UserRole role = UserRole.USER;

	// 정지 여부. 운영자가 정지하면 로그인/토큰 발급이 차단된다(soft, 복구 가능).
	@Column(nullable = false)
	private boolean suspended = false;

	// 알림 수신 여부(내정보 > 알림 켬/끔). 기본 켬.
	@Column(nullable = false)
	private boolean notificationEnabled = true;

	// 회원탈퇴 시각. 값이 있으면 탈퇴(익명화)된 계정이며 로그인/토큰 사용이 막힌다.
	private LocalDateTime withdrawnAt;

	@Column(nullable = false)
	private String oauthProvider; // KAKAO, NAVER, GOOGLE, FACEBOOK

	// 각 소셜 제공자가 발급하는 사용자 고유 ID. (oauthProvider, providerId) 조합이 실제 유니크 키.
	@Column(nullable = false)
	private String providerId;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	@Builder
	public User(String email, String nickname, String profileImageUrl, String oauthProvider, String providerId) {
		this.email = email;
		this.nickname = nickname;
		this.profileImageUrl = profileImageUrl;
		this.oauthProvider = oauthProvider;
		this.providerId = providerId;
		this.createdAt = LocalDateTime.now();
	}

	/**
	 * 프로필 이미지 URL을 외부에 노출할 때 http를 https로 승격한다.
	 * 카카오 등이 http URL로 주는데, https 페이지/앱 WebView의 mixed content 차단과
	 * iOS ATS 차단으로 이미지가 안 보이기 때문. (카카오 CDN은 https 지원, 업로드 https/CDN URL은 그대로)
	 * 내부 로직은 필드(this.profileImageUrl)를 직접 쓰므로 이 getter 정규화의 영향을 받지 않는다.
	 */
	public String getProfileImageUrl() {
		if (profileImageUrl != null && profileImageUrl.startsWith("http://")) {
			return "https://" + profileImageUrl.substring("http://".length());
		}
		return profileImageUrl;
	}

	/**
	 * 소셜 제공자 쪽 최신 프로필로 갱신한다.
	 * 온보딩을 마친 사용자는 본인이 정한 닉네임/프로필을 유지해야 하므로 호출 전에 분기한다(AuthService).
	 */
	public void syncOAuthProfile(String nickname, String profileImageUrl) {
		if (nickname != null && !nickname.isBlank()) {
			this.nickname = nickname;
		}
		if (profileImageUrl != null && !profileImageUrl.isBlank()) {
			this.profileImageUrl = profileImageUrl;
		}
	}

	/**
	 * DB에 값이 비어 있는(널/공백) 필드만 소셜 제공자 값으로 채운다.
	 * 온보딩을 마쳐 본인이 정한 프로필을 유지해야 하는 사용자라도, 애초에 값이 없던 항목은 다음 로그인 때 보충한다.
	 */
	public void fillMissingOAuthProfile(String nickname, String profileImageUrl) {
		if ((this.nickname == null || this.nickname.isBlank()) && nickname != null && !nickname.isBlank()) {
			this.nickname = nickname;
		}
		if ((this.profileImageUrl == null || this.profileImageUrl.isBlank()) && profileImageUrl != null && !profileImageUrl.isBlank()) {
			this.profileImageUrl = profileImageUrl;
		}
	}

	/** 온보딩/프로필 수정 화면에서 사용자가 직접 바꾸는 값. 전달된(널이 아닌) 필드만 반영한다. */
	public void editProfile(String nickname, String profileImageUrl, String profileColor) {
		if (nickname != null && !nickname.isBlank()) {
			this.nickname = nickname.strip();
		}
		if (profileImageUrl != null) {
			this.profileImageUrl = profileImageUrl;
		}
		if (profileColor != null) {
			this.profileColor = profileColor;
		}
	}

	public void completeOnboarding() {
		this.onboardingCompleted = true;
	}

	// ---------- 역할(어드민) ----------

	public boolean isAdmin() {
		return this.role == UserRole.ADMIN;
	}

	public void grantAdmin() {
		this.role = UserRole.ADMIN;
	}

	public void revokeAdmin() {
		this.role = UserRole.USER;
	}

	public boolean isSuspended() {
		return this.suspended;
	}

	public void suspend() {
		this.suspended = true;
	}

	public void unsuspend() {
		this.suspended = false;
	}

	// ---------- 내정보 설정 / 탈퇴 ----------

	public void changeNotificationEnabled(boolean enabled) {
		this.notificationEnabled = enabled;
	}

	public boolean isWithdrawn() {
		return this.withdrawnAt != null;
	}

	/**
	 * 회원탈퇴: 개인 식별 정보를 지우고 '탈퇴한 사용자'로 익명화한다.
	 * 행은 남겨 공유글(북메이트 대화·혼자 북톡)의 작성자 참조를 유지한다.
	 * providerId를 바꿔 같은 소셜 계정으로 다시 로그인하면 새 계정이 만들어지게 한다.
	 */
	public void withdraw() {
		this.withdrawnAt = LocalDateTime.now();
		this.nickname = "탈퇴한 사용자";
		this.email = null;
		this.profileImageUrl = null;
		this.profileColor = null;
		this.providerId = "withdrawn-" + this.id;
		this.notificationEnabled = false;
		this.role = UserRole.USER;
	}
}
