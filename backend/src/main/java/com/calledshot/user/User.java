package com.calledshot.user;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.calledshot.global.entity.BaseTimeEntity;
import com.calledshot.image.Image;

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

	@Column(name = "email_verified_at")
	private LocalDateTime emailVerifiedAt;

	// 원문이 아닌 BCrypt 해시만 저장한다.
	@Column(name = "password_hash", length = 100)
	private String passwordHash;

	@Column(nullable = false, length = 30, unique = true)
	private String nickname;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "profile_image_id")
	private Image profileImage;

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

	/** 이메일 인증을 마친 주소로 가입한다. */
	public static User signUp(String email, LocalDateTime emailVerifiedAt, String passwordHash, String nickname,
			Role role) {
		User user = new User();
		user.email = email;
		user.emailVerifiedAt = emailVerifiedAt;
		user.passwordHash = passwordHash;
		user.nickname = nickname;
		user.role = role;
		user.status = UserStatus.ACTIVE;
		return user;
	}

	/** 소셜 로그인으로 처음 들어온 회원. 이메일·비밀번호 없이 소셜 계정으로만 로그인한다. */
	public static User signUpSocial(String nickname) {
		User user = new User();
		user.nickname = nickname;
		user.role = Role.USER;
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

	public void changeNickname(String nickname) {
		this.nickname = nickname;
	}

	public void changeProfileImage(Image profileImage) {
		this.profileImage = profileImage;
	}

	public void changeRole(Role role) {
		this.role = role;
	}

	public void changePassword(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	/**
	 * 탈퇴 처리. 다시 가입할 수 있도록 이메일을 비우고 개인을 알아볼 수 없게 닉네임을 바꾼다.
	 * 작성한 글은 남기므로 행 자체는 지우지 않는다. 닉네임의 '#'은 가입 규칙상 쓸 수 없는 문자라 다른 회원과 겹치지 않는다.
	 */
	public void withdraw(LocalDateTime now) {
		retireAdmin(now);
		this.nickname = "탈퇴회원#" + id;
	}

	/** 관리자를 뺄 때. 탈퇴와 같지만 그 관리자가 쓴 공지가 같은 이름으로 보이도록 별명은 남긴다. */
	public void retireAdmin(LocalDateTime now) {
		this.status = UserStatus.WITHDRAWN;
		this.email = null;
		this.emailVerifiedAt = null;
		this.passwordHash = null;
		this.profileImage = null;
		this.deletedAt = now;
	}

	/** until 이 null 이면 무기한 정지. */
	public void suspend(LocalDateTime until) {
		this.status = UserStatus.SUSPENDED;
		this.suspendedUntil = until;
	}

	public void unsuspend() {
		this.status = UserStatus.ACTIVE;
		this.suspendedUntil = null;
	}

	/** 정지 기한이 지났으면 다시 활동 상태로 돌린다. */
	public void liftExpiredSuspension(LocalDateTime now) {
		if (status == UserStatus.SUSPENDED && !isSuspendedAt(now)) {
			status = UserStatus.ACTIVE;
			suspendedUntil = null;
		}
	}

}
