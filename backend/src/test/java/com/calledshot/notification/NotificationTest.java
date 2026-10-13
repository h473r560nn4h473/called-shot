package com.calledshot.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.calledshot.comment.CommentService;
import com.calledshot.comment.CommentTargetType;
import com.calledshot.image.TestImages;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/** 알림은 원래 요청이 커밋된 뒤에 만들어지므로 요청마다 실제로 커밋하고 테스트가 끝나면 데이터를 모두 지운다. */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class NotificationTest extends IntegrationTest {

	@Autowired
	CommentService commentService;

	@Autowired
	TransactionTemplate transactionTemplate;

	private String ownerToken;
	private String adminToken;
	private String aliceToken;
	private String bobToken;
	private long postId;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별지기");
		ownerToken = accessTokenFor("me@calledshot.test");
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		aliceToken = tokenOf(insertUser("앨리스"));
		bobToken = tokenOf(insertUser("밥"));
		postId = idOf(mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"추천해 주세요\", \"contentHtml\": \"<p>본문</p>\"}")));
	}

	@AfterEach
	void cleanUp() {
		truncateAllTables();
	}

	private static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private long comment(String token, String content, Long parentId) throws Exception {
		return idOf(mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"%s\", \"parentId\": %s}".formatted(content, parentId))));
	}

	private ResultActions notificationsOf(String token) throws Exception {
		return mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	private ResultActions unreadCountOf(String token) throws Exception {
		return mockMvc.perform(get("/api/notifications/unread-count")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	@Test
	void commentOnMyPostNotifiesMe() throws Exception {
		comment(aliceToken, "좋은 글", null);

		notificationsOf(ownerToken)
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].type").value("COMMENT"))
				.andExpect(jsonPath("$.content[0].targetType").value("POST"))
				.andExpect(jsonPath("$.content[0].targetId").value(postId))
				.andExpect(jsonPath("$.content[0].actor.nickname").value("앨리스"))
				.andExpect(jsonPath("$.content[0].message").value("앨리스님이 회원님의 서신에 답신을 남겼어요."))
				.andExpect(jsonPath("$.content[0].destination.type").value("POST"))
				.andExpect(jsonPath("$.content[0].destination.id").value(postId))
				.andExpect(jsonPath("$.content[0].read").value(false));
		notificationsOf(aliceToken).andExpect(jsonPath("$.content.length()").value(0));
	}

	@Test
	void repliesNotifyRootAuthorMentionedMemberAndPostAuthor() throws Exception {
		long root = comment(aliceToken, "첫 댓글", null);
		long bobReply = comment(bobToken, "밥의 답글", root);
		comment(ownerToken, "주인의 답글", bobReply);

		// 주인: 앨리스 댓글·밥 답글(글에 달린 댓글) / 자기 답글은 알림 없음
		notificationsOf(ownerToken)
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].type").value("COMMENT"))
				.andExpect(jsonPath("$.content[0].actor.nickname").value("밥"));
		// 앨리스: 루트 댓글 작성자라 두 답글 모두
		notificationsOf(aliceToken)
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].type").value("REPLY"))
				.andExpect(jsonPath("$.content[0].actor.nickname").value("별지기"))
				.andExpect(jsonPath("$.content[0].message").value("별지기님이 회원님의 답신에 답신을 남겼어요."))
				.andExpect(jsonPath("$.content[1].type").value("REPLY"));
		// 밥: 주인이 밥의 답글에 답해 언급됨
		notificationsOf(bobToken)
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].type").value("MENTION"))
				.andExpect(jsonPath("$.content[0].message").value("별지기님이 답신에서 회원님을 언급했어요."));
	}

	@Test
	void myOwnCommentDoesNotNotifyMe() throws Exception {
		comment(ownerToken, "제 글이에요", null);

		unreadCountOf(ownerToken).andExpect(jsonPath("$.count").value(0));
	}

	@Test
	void rolledBackCommentLeavesNoNotification() {
		long aliceId = jdbc.queryForObject("SELECT id FROM users WHERE nickname = '앨리스'", Long.class);
		transactionTemplate.executeWithoutResult(status -> {
			commentService.write(CommentTargetType.POST, postId, aliceId, "취소될 댓글", null);
			status.setRollbackOnly();
		});

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class)).isZero();
	}

	@Test
	void reviewApprovalAndRejectionNotifyAuthor() throws Exception {
		long restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		long approved = writtenReview(ownerToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		long rejected = writtenReview(ownerToken, restaurantId, reviewJson(1, "별로", today(), "[]"));

		mockMvc.perform(post("/api/admin/reviews/{id}/approve", approved)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"updatedAt\": \"%s\"}".formatted(updatedAtOf(approved))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/admin/reviews/{id}/reject", rejected)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"reason\": \"영수증이 흐려요\", \"updatedAt\": \"%s\"}".formatted(updatedAtOf(rejected))))
				.andExpect(status().isOk());

		notificationsOf(ownerToken)
				.andExpect(jsonPath("$.content[0].type").value("REVIEW_REJECTED"))
				.andExpect(jsonPath("$.content[0].targetType").value("REVIEW"))
				.andExpect(jsonPath("$.content[0].targetId").value(rejected))
				.andExpect(jsonPath("$.content[0].actor").doesNotExist())
				.andExpect(jsonPath("$.content[0].destination.type").value("MY_REVIEWS"))
				.andExpect(jsonPath("$.content[0].destination.id").doesNotExist())
				.andExpect(jsonPath("$.content[1].type").value("REVIEW_APPROVED"))
				.andExpect(jsonPath("$.content[1].targetId").value(approved))
				.andExpect(jsonPath("$.content[1].destination.type").value("RESTAURANT"))
				.andExpect(jsonPath("$.content[1].destination.id").value(restaurantId));
	}

	@Test
	void commentOnMyReviewLeadsToTheRestaurant() throws Exception {
		long restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		long reviewId = writtenReview(ownerToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		jdbc.update("UPDATE review SET status = 'APPROVED' WHERE id = ?", reviewId);

		mockMvc.perform(post("/api/reviews/{id}/comments", reviewId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\": \"저도 가 볼게요\"}"))
				.andExpect(status().isCreated());

		notificationsOf(ownerToken)
				.andExpect(jsonPath("$.content[0].type").value("COMMENT"))
				.andExpect(jsonPath("$.content[0].targetType").value("REVIEW"))
				.andExpect(jsonPath("$.content[0].destination.type").value("RESTAURANT"))
				.andExpect(jsonPath("$.content[0].destination.id").value(restaurantId));
	}

	private LocalDateTime updatedAtOf(long reviewId) {
		return jdbc.queryForObject("SELECT updated_at FROM review WHERE id = ?", LocalDateTime.class, reviewId);
	}

	@Test
	void menuSubmissionResultNotifiesSubmitter() throws Exception {
		long restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		long submissionId = submittedMenus(ownerToken, restaurantId, "[{\"name\": \"김치찌개\", \"price\": 9000}]");

		approveAllMenus(adminToken, submissionId).andExpect(status().isOk());

		notificationsOf(ownerToken)
				.andExpect(jsonPath("$.content[0].type").value("MENU_APPROVED"))
				.andExpect(jsonPath("$.content[0].targetType").value("MENU_SUBMISSION"))
				.andExpect(jsonPath("$.content[0].targetId").value(submissionId))
				.andExpect(jsonPath("$.content[0].destination.type").value("MY_MENU_SUBMISSIONS"));
	}

	private long storeReport(String json) throws Exception {
		var request = multipart("/api/store-reports").file(jsonPart(json));
		if (json.contains("CLOSURE")) {
			request.file(TestImages.png("evidence", 10, 10));
		}
		return idOf(mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)));
	}

	@Test
	void storeReportResultLeadsToRestaurantOrMyReports() throws Exception {
		long restaurantId = insertRestaurant("1002", "별분식", "음식 › 기타 간이 › 김밥/만두/분식", 37.5665, 126.9780);
		long other = insertRestaurant("1003", "고둥분식", "음식 › 기타 간이 › 김밥/만두/분식", 37.5665, 126.9780);
		long updated = storeReport("{\"type\": \"UPDATE\", \"restaurantId\": %d, \"name\": \"별김밥\"}"
				.formatted(restaurantId));
		long closed = storeReport("{\"type\": \"CLOSURE\", \"restaurantId\": %d}".formatted(other));
		long third = insertRestaurant("1004", "바다분식", "음식 › 기타 간이 › 김밥/만두/분식", 37.5665, 126.9780);
		long rejected = storeReport("{\"type\": \"UPDATE\", \"restaurantId\": %d, \"name\": \"바다김밥\"}"
				.formatted(third));

		mockMvc.perform(post("/api/admin/store-reports/{id}/approve", updated)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)).andExpect(status().isOk());
		mockMvc.perform(post("/api/admin/store-reports/{id}/approve", closed)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)).andExpect(status().isOk());
		mockMvc.perform(post("/api/admin/store-reports/{id}/reject", rejected)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"reason\": \"이름이 그대로예요\"}"))
				.andExpect(status().isOk());

		notificationsOf(ownerToken)
				.andExpect(jsonPath("$.content[0].type").value("STORE_REPORT_REJECTED"))
				.andExpect(jsonPath("$.content[0].message").value("가게 제보가 반려됐어요. 사유를 확인해 주세요."))
				.andExpect(jsonPath("$.content[0].destination.type").value("MY_STORE_REPORTS"))
				.andExpect(jsonPath("$.content[1].type").value("STORE_REPORT_APPROVED"))
				.andExpect(jsonPath("$.content[1].targetId").value(closed))
				.andExpect(jsonPath("$.content[1].destination.type").value("MY_STORE_REPORTS"))
				.andExpect(jsonPath("$.content[2].type").value("STORE_REPORT_APPROVED"))
				.andExpect(jsonPath("$.content[2].message").value("가게 제보가 반영됐어요."))
				.andExpect(jsonPath("$.content[2].destination.type").value("RESTAURANT"))
				.andExpect(jsonPath("$.content[2].destination.id").value(restaurantId));
	}

	@Test
	void reportResultNotifiesReporters() throws Exception {
		long commentId = comment(ownerToken, "거친 댓글", null);
		for (String token : new String[] {aliceToken, bobToken}) {
			mockMvc.perform(post("/api/reports")
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"targetType\": \"POST\", \"targetId\": %d, \"reason\": \"SPAM\"}".formatted(postId)));
		}
		mockMvc.perform(post("/api/reports")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"targetType\": \"COMMENT\", \"targetId\": %d, \"reason\": \"ABUSE\"}".formatted(commentId)));

		mockMvc.perform(post("/api/admin/reports/POST/{id}/resolve", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)).andExpect(status().isNoContent());
		mockMvc.perform(post("/api/admin/reports/COMMENT/{id}/reject", commentId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)).andExpect(status().isNoContent());

		notificationsOf(aliceToken)
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].type").value("REPORT_REJECTED"))
				.andExpect(jsonPath("$.content[0].targetType").value("COMMENT"))
				.andExpect(jsonPath("$.content[0].message").value("신고하신 답신 검토 결과: 규정 위반이 아니었어요."))
				// 댓글은 따로 보는 화면이 없어 댓글이 달린 글로 간다
				.andExpect(jsonPath("$.content[0].destination.type").value("POST"))
				.andExpect(jsonPath("$.content[0].destination.id").value(postId))
				.andExpect(jsonPath("$.content[1].type").value("REPORT_RESOLVED"))
				.andExpect(jsonPath("$.content[1].message").value("신고하신 서신 검토 결과: 숨김 처리했어요."))
				// 숨긴 글은 신고한 사람이 볼 수 없으니 갈 곳이 없다
				.andExpect(jsonPath("$.content[1].destination").doesNotExist());
		notificationsOf(bobToken)
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].type").value("REPORT_RESOLVED"));
	}

	@Test
	void suspensionNotifiesMember() throws Exception {
		long aliceId = jdbc.queryForObject("SELECT id FROM users WHERE nickname = '앨리스'", Long.class);

		mockMvc.perform(post("/api/admin/users/{id}/suspend", aliceId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"days\": 3, \"reason\": \"도배\"}"))
				.andExpect(status().isNoContent());

		assertThat(jdbc.queryForList("SELECT type FROM notification WHERE recipient_id = ?", String.class, aliceId))
				.containsExactly("ACCOUNT_SUSPENDED");
	}

	@Test
	void readOneAndReadAll() throws Exception {
		comment(aliceToken, "하나", null);
		comment(bobToken, "둘", null);
		comment(aliceToken, "셋", null);
		unreadCountOf(ownerToken).andExpect(jsonPath("$.count").value(3));
		String body = notificationsOf(ownerToken).andReturn().getResponse().getContentAsString();
		long newest = ((Number) JsonPath.read(body, "$.content[0].id")).longValue();

		mockMvc.perform(post("/api/notifications/{id}/read", newest)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isNoContent());
		mockMvc.perform(post("/api/notifications/{id}/read", newest)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isNoContent());
		unreadCountOf(ownerToken).andExpect(jsonPath("$.count").value(2));
		notificationsOf(ownerToken).andExpect(jsonPath("$.content[0].read").value(true));

		mockMvc.perform(post("/api/notifications/read-all").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isNoContent());
		unreadCountOf(ownerToken).andExpect(jsonPath("$.count").value(0));
	}

	@Test
	void cannotReadSomeoneElsesNotification() throws Exception {
		comment(aliceToken, "좋은 글", null);
		String body = notificationsOf(ownerToken).andReturn().getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.content[0].id")).longValue();

		mockMvc.perform(post("/api/notifications/{id}/read", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
		unreadCountOf(ownerToken).andExpect(jsonPath("$.count").value(1));
	}

	@Test
	void notificationsNeedLogin() throws Exception {
		mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
	}

}
