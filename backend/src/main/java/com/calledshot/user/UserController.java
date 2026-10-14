package com.calledshot.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.auth.RefreshTokenCookie;
import com.calledshot.global.security.AuthUser;
import com.calledshot.user.dto.ExistsResponse;
import com.calledshot.user.dto.MeResponse;
import com.calledshot.user.dto.NicknameChangeRequest;
import com.calledshot.user.dto.PasswordChangeRequest;
import com.calledshot.user.dto.SignupRequest;
import com.calledshot.user.dto.SignupResponse;
import com.calledshot.user.dto.WithdrawRequest;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {

	private final UserService userService;
	private final RefreshTokenCookie refreshTokenCookie;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public SignupResponse signUp(@Valid @RequestBody SignupRequest request) {
		return userService.signUp(request);
	}

	@GetMapping("/me")
	public MeResponse me(@AuthenticationPrincipal AuthUser authUser) {
		return userService.getMe(authUser.id());
	}

	@PatchMapping("/me")
	public MeResponse changeNickname(@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestBody NicknameChangeRequest request) {
		return userService.changeNickname(authUser.id(), request.nickname());
	}

	/** 사진은 다시 인코딩해 저장하므로(위치 정보 등 EXIF 제거) 응답의 주소로 받은 파일은 올린 원본과 다르다. */
	@PutMapping(path = "/me/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public MeResponse changeProfileImage(@AuthenticationPrincipal AuthUser authUser,
			@RequestParam("file") MultipartFile file) {
		return userService.changeProfileImage(authUser.id(), file);
	}

	@DeleteMapping("/me/profile-image")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void removeProfileImage(@AuthenticationPrincipal AuthUser authUser) {
		userService.removeProfileImage(authUser.id());
	}

	@PostMapping("/me/terms-agreement")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void agreeToTerms(@AuthenticationPrincipal AuthUser authUser) {
		userService.agreeToTerms(authUser.id());
	}

	/** 모든 기기의 Refresh 토큰이 지워지므로 이 브라우저의 쿠키도 함께 지우고 다시 로그인하게 한다. */
	@PatchMapping("/me/password")
	public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestBody PasswordChangeRequest request) {
		userService.changePassword(authUser.id(), request.currentPassword(), request.newPassword());
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
				.build();
	}

	@DeleteMapping("/me")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void withdraw(@AuthenticationPrincipal AuthUser authUser, @Valid @RequestBody WithdrawRequest request) {
		userService.withdraw(authUser.id(), request.password(), request.confirmation());
	}

	/**
	 * 가입·닉네임 변경 화면에서 닉네임 중복을 미리 확인한다.
	 * 이메일은 확인해 주지 않는다. 가입 여부는 인증 메일로 주소 주인에게만 알린다.
	 */
	@GetMapping("/exists")
	public ExistsResponse exists(
			@RequestParam @NotBlank(message = "별명을 입력해 주세요.") String nickname) {
		return new ExistsResponse(userService.nicknameExists(nickname));
	}

}
