package com.calledshot.user;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.calledshot.global.entity.BaseTimeEntity;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(length = 100, unique = true)
	private String email;

	// 원문이 아닌 BCrypt 해시만 저장한다.
	@Column(name = "password_hash", length = 100)
	private String passwordHash;

	@Column(nullable = false, length = 30, unique = true)
	private String nickname;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Role role;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private UserStatus status;

	@Column(name = "suspended_until")
	private LocalDateTime suspendedUntil;

	@Column(name = "deleted_at")
	private LocalDateTime deletedAt;

	public static User signUp(String email, String passwordHash, String nickname, Role role) {
		User user = new User();
		user.email = email;
		user.passwordHash = passwordHash;
		user.nickname = nickname;
		user.role = role;
		user.status = UserStatus.ACTIVE;
		return user;
	}

	public boolean isActive() {
		return status == UserStatus.ACTIVE;
	}

	/** 정지 상태이고 정지 기한이 아직 지나지 않았는가. 기한이 없으면 무기한 정지로 본다. */
	public boolean isSuspendedAt(LocalDateTime now) {
		return status == UserStatus.SUSPENDED && (suspendedUntil == null || suspendedUntil.isAfter(now));
	}

	/** 정지 기한이 지났으면 다시 활동 상태로 돌린다. */
	public void liftExpiredSuspension(LocalDateTime now) {
		if (status == UserStatus.SUSPENDED && !isSuspendedAt(now)) {
			status = UserStatus.ACTIVE;
			suspendedUntil = null;
		}
	}

}
