package com.calledshot.post;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.security.AuthUser;
import com.calledshot.post.dto.PostRequest;
import com.calledshot.support.IntegrationTest;
import com.calledshot.user.Role;

/**
 * 저장 버튼을 두 번 눌러 같은 이미지가 든 글이 동시에 두 개 저장돼도 이미지는 한 글에만 붙어야 한다.
 * 둘 다 붙으면 한 글을 지울 때 다른 글의 이미지까지 사라진다. 파일을 남기지 않도록 이미지는 DB에 직접 넣는다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PostImageRaceTest extends IntegrationTest {

	@Autowired
	PostService postService;

	private long userId;
	private String imageUrl;

	@BeforeEach
	void setUp() {
		userId = insert("INSERT INTO users (nickname, role, status, created_at, updated_at)"
				+ " VALUES ('두번저장', 'USER', 'ACTIVE', NOW(6), NOW(6))");
		String path = "post/race-" + UUID.randomUUID() + ".png";
		insert("INSERT INTO image (uploader_id, purpose, stored_path, content_type, size_bytes, width, height,"
				+ " created_at) VALUES (?, 'POST', ?, 'image/png', 1, 1, 1, NOW(6))", userId, path);
		imageUrl = "/uploads/" + path;
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("UPDATE image SET target_id = NULL WHERE uploader_id = ?", userId);
		jdbc.update("DELETE FROM post WHERE user_id = ?", userId);
		jdbc.update("DELETE FROM image WHERE uploader_id = ?", userId);
		jdbc.update("DELETE FROM users WHERE id = ?", userId);
	}

	private long insert(String sql, Object... args) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
			for (int i = 0; i < args.length; i++) {
				statement.setObject(i + 1, args[i]);
			}
			return statement;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	@RepeatedTest(3)
	void doubleSubmitAttachesImageToOnePostOnly() throws Exception {
		PostRequest request = new PostRequest(null, "사진 글", "<p>본문</p><img src=\"" + imageUrl + "\">", false);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		List<Future<Object>> results = List.of(
				executor.submit(() -> {
					start.await();
					return postService.write(new AuthUser(userId, Role.USER), request);
				}),
				executor.submit(() -> {
					start.await();
					return postService.write(new AuthUser(userId, Role.USER), request);
				}));
		start.countDown();
		for (Future<Object> result : results) {
			result.get();
		}
		executor.shutdown();

		List<Long> postsShowingImage = jdbc.queryForList(
				"SELECT id FROM post WHERE user_id = ? AND content_html LIKE '%<img%'", Long.class, userId);
		assertThat(postsShowingImage).hasSize(1);
		assertThat(jdbc.queryForObject("SELECT target_id FROM image WHERE uploader_id = ?", Long.class, userId))
				.isEqualTo(postsShowingImage.getFirst());
	}

}
