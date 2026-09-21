package com.calledshot.post;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.post.dto.PostDetail;
import com.calledshot.post.dto.PostListResponse;
import com.calledshot.post.dto.PostRequest;
import com.calledshot.post.dto.PostSummary;
import com.calledshot.user.Role;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;

/**
 * 게시판. 일반 글은 회원 누구나 쓰고 공지는 관리자만 쓴다(공지만 상단 고정 가능). 수정·삭제는 작성자만 한다.
 * 본문은 저장하기 전에 허용한 태그만 남기고 걸러 낸다.
 */
@Service
@RequiredArgsConstructor
public class PostService {

	private final PostRepository postRepository;
	private final UserRepository userRepository;
	private final HtmlSanitizer htmlSanitizer;
	private final Clock clock;

	/** 검색어가 없으면 고정 공지는 첫 페이지 위에 따로 주고 목록에서는 뺀다. 검색할 때는 모든 글에서 찾는다. */
	@Transactional(readOnly = true)
	public PostListResponse list(String keyword, PostSearch.Field field, Pageable pageable) {
		boolean searching = keyword != null && !keyword.isBlank();
		Specification<Post> spec = PostSearch.visible();
		spec = searching ? spec.and(PostSearch.matches(keyword.strip(), field)) : spec.and(PostSearch.notPinned());
		List<PostSummary> pinned = !searching && pageable.getPageNumber() == 0
				? postRepository.findPinned().stream().map(PostSummary::from).toList()
				: List.of();
		return new PostListResponse(pinned, PageResponse.of(postRepository.findAll(spec, pageable), PostSummary::from));
	}

	@Transactional(readOnly = true)
	public PostDetail detail(Long postId) {
		return PostDetail.of(publicPost(postId), null);
	}

	@Transactional
	public PostDetail write(AuthUser authUser, PostRequest request) {
		User author = userRepository.findById(authUser.id())
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (request.type() == PostType.NOTICE && authUser.role() != Role.ADMIN) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		checkPinnable(request.type(), request.pinned());
		HtmlSanitizer.Result content = sanitize(request.contentHtml());
		Post post = postRepository.save(Post.write(request.type(), author, request.title(), content.html(),
				content.text(), request.pinned()));
		return PostDetail.of(post, null);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PostDetail edit(Long userId, Long postId, PostRequest request) {
		Post post = ownPost(userId, postId);
		checkPinnable(post.getType(), request.pinned());
		HtmlSanitizer.Result content = sanitize(request.contentHtml());
		post.edit(request.title(), content.html(), content.text(), request.pinned());
		postRepository.flush();
		return PostDetail.of(post, null);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void delete(Long userId, Long postId) {
		ownPost(userId, postId).delete(LocalDateTime.now(clock));
	}

	private Post publicPost(Long postId) {
		return postRepository.findWithAuthor(postId)
				.filter(Post::isPublic)
				.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
	}

	/** 추천·댓글 처리와 겹치지 않도록 글 행을 잠그고 읽는다(READ COMMITTED 에서 최신 값을 다시 읽는다). */
	private Post ownPost(Long userId, Long postId) {
		Post post = postRepository.findByIdForUpdate(postId)
				.filter(Post::isPublic)
				.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		if (!post.isWrittenBy(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return post;
	}

	private static void checkPinnable(PostType type, boolean pinned) {
		if (pinned && type != PostType.NOTICE) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "상단 고정은 공지에만 할 수 있습니다.");
		}
	}

	/** 걸러 내고 나서 글자도 이미지도 남지 않으면(스크립트만 있던 본문 등) 빈 글로 본다. */
	private HtmlSanitizer.Result sanitize(String html) {
		HtmlSanitizer.Result content = htmlSanitizer.sanitize(html);
		if (content.text().isBlank() && content.imagePaths().isEmpty()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "내용을 입력해 주세요.");
		}
		return content;
	}

}
