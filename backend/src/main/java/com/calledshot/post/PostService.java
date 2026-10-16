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
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.AuthUser;
import com.calledshot.global.web.PageResponse;
import com.calledshot.image.ProcessedImage;
import com.calledshot.post.dto.PostDetail;
import com.calledshot.post.dto.PostImageResponse;
import com.calledshot.post.dto.PostListResponse;
import com.calledshot.post.dto.PostRequest;
import com.calledshot.post.dto.PostSummary;
import com.calledshot.user.Role;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;
import com.calledshot.vote.VoteService;
import com.calledshot.vote.VoteTargetType;

/**
 * 게시판. 일반 글은 회원 누구나 쓰고 공지는 관리자만 쓴다(공지만 상단 고정 가능). 수정·삭제는 작성자만 한다.
 * 본문은 저장하기 전에 허용한 태그만 남기고 걸러 내며 본문에 든 이미지만 글에 붙인다.
 */
@Service
@RequiredArgsConstructor
public class PostService {

	private final PostRepository postRepository;
	private final UserRepository userRepository;
	private final PostImages postImages;
	private final TransactionTemplate transactionTemplate;
	private final PostViewCounter viewCounter;
	private final VoteService voteService;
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

	/**
	 * viewerKey(회원은 "u:id"이고 비회원은 IP·브라우저 정보 해시)가 이 글을 24시간 안에 처음 볼 때만 조회수를 올린다.
	 * 응답은 올린 뒤의 조회수를 싣는다. 신고로 숨겨진 글은 작성자 본인만 볼 수 있고 조회수는 세지 않는다.
	 */
	@Transactional
	public PostDetail detail(Long postId, String viewerKey, Long viewerId) {
		Post post = postRepository.findWithAuthor(postId)
				.filter(found -> found.isPublic() || found.getDeletedAt() == null && found.isWrittenBy(viewerId))
				.orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
		PostDetail detail = PostDetail.of(post,
				voteService.myVotes(VoteTargetType.POST, viewerId, List.of(postId)).get(postId));
		if (!post.isPublic() || !viewCounter.isFirstView(postId, viewerKey)) {
			return detail;
		}
		postRepository.increaseViewCount(postId);
		return detail.withViewCount(detail.viewCount() + 1);
	}

	/** 공지 권한은 토큰이 아니라 DB의 지금 권한으로 확인한다(토큰은 권한을 잃은 뒤에도 잠시 남는다). */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PostDetail write(AuthUser authUser, PostRequest request) {
		User author = userRepository.findById(authUser.id())
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (request.type() == PostType.NOTICE && author.getRole() != Role.ADMIN) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		if (request.type() != PostType.NOTICE && author.getRole() == Role.ADMIN) {
			throw new BusinessException(ErrorCode.ADMIN_NOT_ALLOWED);
		}
		checkPinnable(request.type(), request.pinned());
		HtmlSanitizer.Result content = postImages.sanitize(request.contentHtml(), author.getId(), null);
		Post post = postRepository.save(Post.write(request.type(), author, request.title(), content.html(),
				content.text(), request.pinned()));
		postImages.sync(post.getId(), content.imagePaths());
		return PostDetail.of(post, null);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PostDetail edit(Long userId, Long postId, PostRequest request) {
		Post post = ownPost(userId, postId);
		if (post.getType() == PostType.NOTICE && !isAdminNow(userId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		checkPinnable(post.getType(), request.pinned());
		HtmlSanitizer.Result content = postImages.sanitize(request.contentHtml(), userId, postId);
		post.edit(request.title(), content.html(), content.text(), request.pinned());
		postImages.sync(postId, content.imagePaths());
		postRepository.flush();
		return PostDetail.of(post, null);
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void delete(Long userId, Long postId) {
		ownPost(userId, postId).delete(LocalDateTime.now(clock));
		postImages.deleteAllOf(postId);
	}

	@Transactional(readOnly = true)
	public PageResponse<PostSummary> myPosts(Long userId, Pageable pageable) {
		return PageResponse.of(postRepository.findByAuthorIdAndDeletedAtIsNullOrderByIdDesc(userId, pageable),
				PostSummary::from);
	}

	/**
	 * 에디터에서 올린 이미지. 글을 저장할 때 본문에 들어 있으면 그 글에 붙는다.
	 * 사진 처리는 DB 연결을 잡지 않도록 트랜잭션 밖에서 하고 그 전과 저장할 때 하루 한도를 확인한다.
	 */
	public PostImageResponse uploadImage(Long userId, MultipartFile file) {
		transactionTemplate.executeWithoutResult(status -> postImages.checkUploadLimit(userId));
		ProcessedImage prepared = postImages.prepare(file);
		return transactionTemplate.execute(status -> PostImageResponse.from(postImages.upload(userId, prepared)));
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

	private boolean isAdminNow(Long userId) {
		return userRepository.findById(userId).map(User::getRole).filter(role -> role == Role.ADMIN).isPresent();
	}

	private static void checkPinnable(PostType type, boolean pinned) {
		if (pinned && type != PostType.NOTICE) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "상단 고정은 공지에만 할 수 있습니다.");
		}
	}

}
