package com.calledshot.post;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.security.AuthUser;
import com.calledshot.global.security.SecureTokens;
import com.calledshot.post.dto.PostDetail;
import com.calledshot.post.dto.PostImageResponse;
import com.calledshot.post.dto.PostListResponse;
import com.calledshot.post.dto.PostRequest;

/** 목록·상세는 로그인 없이 볼 수 있다. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/posts")
public class PostController {

	private final PostService postService;

	/** q: 검색어. field: title | title_content(기본) | author. 20개씩 최신순. */
	@GetMapping
	public PostListResponse list(
			@RequestParam(required = false) @Size(max = 50, message = "검색어는 50자 이하로 입력해 주세요.") String q,
			@RequestParam(defaultValue = "title_content") String field,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return postService.list(q, PostSearch.Field.from(field),
				PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
	}

	/** 조회수를 한 사람당 하루 한 번만 세려고 회원은 회원 id 로 구분하고 비회원은 IP·브라우저 정보의 해시로 구분한다. */
	@GetMapping("/{id}")
	public PostDetail detail(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			HttpServletRequest request) {
		String viewerKey = authUser != null
				? "u:" + authUser.id()
				: "a:" + SecureTokens.sha256Hex(request.getRemoteAddr() + "|" + request.getHeader(HttpHeaders.USER_AGENT));
		return postService.detail(id, viewerKey, authUser == null ? null : authUser.id());
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public PostDetail write(@AuthenticationPrincipal AuthUser authUser, @Valid @RequestBody PostRequest request) {
		return postService.write(authUser, request);
	}

	/** 에디터에서 이미지를 넣을 때 먼저 올리고 돌려받은 주소를 본문의 img 에 쓴다. */
	@PostMapping(path = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public PostImageResponse uploadImage(@AuthenticationPrincipal AuthUser authUser,
			@RequestPart("file") MultipartFile file) {
		return postService.uploadImage(authUser.id(), file);
	}

	@PutMapping("/{id}")
	public PostDetail edit(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id,
			@Valid @RequestBody PostRequest request) {
		return postService.edit(authUser.id(), id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long id) {
		postService.delete(authUser.id(), id);
	}

}
