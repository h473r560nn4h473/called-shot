package com.calledshot.post;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.calledshot.global.error.ErrorCode;
import com.calledshot.moderation.ContentFilter;
import com.calledshot.moderation.ModeratedContent;
import com.calledshot.moderation.ModerationTarget;
import com.calledshot.moderation.ModerationTargetType;

/**
 * 게시글 신고·관리. 공개된 일반 글만 신고할 수 있다(공지는 관리자가 쓴 글이라 신고를 받지 않는다).
 * 관리자 화면에는 제목을 보여 준다.
 */
@Component
@RequiredArgsConstructor
public class PostModerationTarget implements ModerationTarget {

	private final PostRepository postRepository;
	private final PostImages postImages;
	private final Clock clock;

	@Override
	public ModerationTargetType type() {
		return ModerationTargetType.POST;
	}

	@Override
	public ErrorCode notFound() {
		return ErrorCode.POST_NOT_FOUND;
	}

	@Override
	public Optional<ModeratedContent> lock(Long targetId) {
		return postRepository.findByIdForUpdate(targetId).map(PostModerationTarget::toContent);
	}

	@Override
	public void hide(Long targetId) {
		postRepository.setHidden(targetId, true);
	}

	@Override
	public void unhide(Long targetId) {
		postRepository.setHidden(targetId, false);
	}

	/** 작성자가 지울 때처럼 본문 이미지도 함께 지운다. */
	@Override
	public void delete(Long targetId) {
		postRepository.findById(targetId).orElseThrow().delete(LocalDateTime.now(clock));
		postImages.deleteAllOf(targetId);
	}

	@Override
	public Map<Long, ModeratedContent> findAll(Collection<Long> targetIds) {
		return postRepository.findAllById(targetIds).stream()
				.map(PostModerationTarget::toContent)
				.collect(Collectors.toMap(ModeratedContent::id, Function.identity()));
	}

	@Override
	public Page<ModeratedContent> list(ContentFilter filter, Pageable pageable) {
		Page<Post> page = switch (filter) {
			case ALL -> postRepository.findAll(pageable);
			case HIDDEN -> postRepository.findByHiddenTrueAndDeletedAtIsNull(pageable);
			case DELETED -> postRepository.findByDeletedAtIsNotNull(pageable);
		};
		return page.map(PostModerationTarget::toContent);
	}

	private static ModeratedContent toContent(Post post) {
		return new ModeratedContent(post.getId(), post.getAuthor().getId(), post.getTitle(), post.isPublic(),
				post.isPublic() && post.getType() != PostType.NOTICE, post.isHidden(), post.getDeletedAt() != null,
				post.getCreatedAt());
	}

}
