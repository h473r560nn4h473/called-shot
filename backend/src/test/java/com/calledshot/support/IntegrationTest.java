package com.calledshot.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.random.RandomGenerator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.UriComponentsBuilder;

import com.calledshot.TestcontainersConfiguration;
import com.calledshot.auth.social.SignedCookieAuthorizationRequestRepository;
import com.calledshot.auth.verification.VerificationPurpose;
import com.calledshot.auth.verification.VerificationTicketCookie;
import com.calledshot.global.security.JwtProvider;
import com.calledshot.image.TestImages;
import com.calledshot.restaurant.FoodGroup;
import com.calledshot.user.Role;
import com.calledshot.user.TermsVersion;
import com.calledshot.user.UserAccessCache;
import com.jayway.jsonpath.JsonPath;

/**
 * 실제 MariaDB(Testcontainers)로 앱 전체를 띄우는 테스트의 공통 설정. 각 테스트는 끝나면 롤백된다.
 * 카카오·공공데이터 키는 환경변수와 상관없이 비워 둔다(카카오 연동이 필요한 테스트는 KakaoEnabledTest가 다시 켠다).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestClockConfig.class, TestMailConfig.class, FakeOAuth2Config.class})
@Transactional
@TestPropertySource(properties = {
		"kakao.rest-api-key=",
		"public-data.service-key=",
		"jwt.secret=Y2FsbGVkLXNob3QtdGVzdC1zZWNyZXQta2V5LTMyLWJ5dGVzISE=",
		"app.upload.dir=build/test-uploads",
		"app.upload.private-dir=build/test-uploads-private",
		"app.base-url=https://calledshot.test",
		"spring.jpa.properties.hibernate.generate_statistics=true",
		"spring.security.oauth2.client.registration.google.client-id=test-google",
		"spring.security.oauth2.client.registration.naver.client-id=test-naver",
		"spring.security.oauth2.client.registration.kakao.client-id=test-kakao"})
public abstract class IntegrationTest {

	private static final AtomicInteger HELPER_ADDRESSES = new AtomicInteger();

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected JdbcTemplate jdbc;

	@MockitoBean
	protected RandomGenerator randomGenerator;

	@Autowired
	protected MutableClock clock;

	@Autowired
	protected EntityManager entityManager;

	@Autowired
	protected RecordingMailService mails;

	@Autowired
	protected JwtProvider jwtProvider;

	@Autowired
	protected UserAccessCache userAccessCache;

	/**
	 * 테스트 트랜잭션 안에서는 JPA가 한 번 읽은 엔티티를 기억해 둔다. JdbcTemplate으로 DB를 직접 바꾼 뒤에는
	 * 이 기억을 비워야 다음 조회가 바뀐 값을 읽는다.
	 */
	protected void clearPersistenceContext() {
		entityManager.flush();
		entityManager.clear();
	}

	// 회원 상태 캐시도 테스트끼리 공유된다(데이터를 비우면 같은 회원 id 가 다시 쓰일 수 있다).
	@BeforeEach
	void clearUserAccessCache() {
		userAccessCache.clear();
	}

	// 시계는 테스트끼리 공유되므로 앞 테스트에서 흘려보낸 시간이 남지 않게 매번 되돌린다.
	@BeforeEach
	void resetClock() {
		clock.setInstant(Instant.now());
		mails.clear();
	}

	/** 이메일 인증을 거쳐 비밀번호 password1 로 가입하고 회원 id를 돌려준다. */
	protected long signUp(String email, String nickname) throws Exception {
		String token = verifiedTokenFor(email, "SIGNUP");
		String body = mockMvc.perform(post("/api/users")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"verificationToken\": \"%s\", \"password\": \"password1\", \"nickname\": \"%s\", \"agreedToTerms\": true}"
								.formatted(token, nickname)))
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	/** 관리자는 서버 명령으로만 만든다. 테스트에서는 가입시킨 뒤 권한만 바꾼다. */
	protected long signUpAdmin(String email, String nickname) throws Exception {
		long id = signUp(email, nickname);
		jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", id);
		// 트랜잭션 없이 도는 테스트는 기억해 둔 엔티티가 없다
		if (TransactionSynchronizationManager.isActualTransactionActive()) {
			clearPersistenceContext();
		}
		userAccessCache.clear();
		return id;
	}

	protected ResultActions login(String email, String password) throws Exception {
		return mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)));
	}

	/** 가장 최근에 받은 메일의 6자리 인증코드. */
	protected String lastCodeSentTo(String email) {
		var sent = mails.sentTo(email);
		Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(sent.getLast().body());
		if (!matcher.find()) {
			throw new IllegalStateException("인증코드 메일이 없습니다: " + email);
		}
		return matcher.group(1);
	}

	/** 인증코드를 요청·확인해 받은 인증 토큰. purpose 는 SIGNUP 또는 PASSWORD_RESET. */
	protected String verifiedTokenFor(String email, String purpose) throws Exception {
		// 도우미로 만드는 계정은 서로 다른 곳에서 가입한 것처럼 보내 IP 마다 세는 발송 한도에 걸리지 않게 한다
		int helperCall = HELPER_ADDRESSES.getAndIncrement();
		String remoteAddr = "10.77." + (helperCall / 250) % 250 + "." + (helperCall % 250 + 1);
		// 코드는 요청한 브라우저만 확인할 수 있으므로 요청 응답의 표 쿠키를 확인에 싣는다
		Cookie ticket = mockMvc.perform(post("/api/auth/email-verifications")
						.with(request -> {
							request.setRemoteAddr(remoteAddr);
							return request;
						})
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\": \"%s\", \"purpose\": \"%s\"}".formatted(email, purpose)))
				.andReturn().getResponse()
				.getCookie(VerificationTicketCookie.name(VerificationPurpose.valueOf(purpose)));
		String body = mockMvc.perform(post("/api/auth/email-verifications/confirm")
						.cookie(ticket)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\": \"%s\", \"purpose\": \"%s\", \"code\": \"%s\"}"
								.formatted(email, purpose, lastCodeSentTo(email))))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.verificationToken");
	}

	/** 소셜 로그인을 시작해 받은 인가 요청 쿠키와 state 를 그대로 들고 콜백으로 돌아온 응답. */
	protected MockHttpServletResponse socialLogin(String provider, String providerUserId) throws Exception {
		MockHttpServletResponse authorization = mockMvc.perform(get("/api/oauth2/authorization/" + provider))
				.andReturn().getResponse();
		return socialCallback(provider, providerUserId, authorization);
	}

	/** 인가 요청 응답(제공자로 보내는 302)에 이어 가짜 제공자가 code 를 붙여 콜백으로 돌려보낸 요청의 응답. */
	protected MockHttpServletResponse socialCallback(String provider, String code,
			MockHttpServletResponse authorization) throws Exception {
		return mockMvc.perform(get("/api/login/oauth2/code/" + provider)
						.param("code", code)
						.param("state", stateOf(authorization))
						.cookie(authorization.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME)))
				.andReturn().getResponse();
	}

	protected static String stateOf(MockHttpServletResponse authorization) {
		return stateIn(authorization.getHeader(HttpHeaders.LOCATION));
	}

	/** 제공자로 보내는 인가 주소에 붙은 state 값 */
	protected static String stateIn(String authorizationUrl) {
		String encoded = UriComponentsBuilder.fromUriString(authorizationUrl).build().getQueryParams().getFirst("state");
		return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
	}

	/** 소셜 로그인 후 Refresh 쿠키로 재발급받은 Access 토큰. 약관에 동의한 회원으로 만든다. */
	protected String accessTokenForSocial(String provider, String providerUserId) throws Exception {
		String token = accessTokenForNewSocial(provider, providerUserId);
		jdbc.update("UPDATE users SET terms_agreed_at = NOW(6), terms_version = ? WHERE email IS NULL AND terms_version IS NULL",
				TermsVersion.CURRENT);
		if (TransactionSynchronizationManager.isActualTransactionActive()) {
			clearPersistenceContext();
		}
		userAccessCache.clear();
		return token;
	}

	/** 처음 소셜 로그인해 아직 약관에 동의하지 않은 회원의 Access 토큰 */
	protected String accessTokenForNewSocial(String provider, String providerUserId) throws Exception {
		Cookie refresh = socialLogin(provider, providerUserId).getCookie("refresh_token");
		String body = mockMvc.perform(post("/api/auth/reissue").cookie(refresh))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	/**
	 * 메뉴판 사진(10×10 png)과 메뉴 목록으로 메뉴 신청. items 는 JSON 배열 문자열이다.
	 * 예: name 이 "김치찌개"이고 price 가 9000 인 항목 하나를 담은 배열.
	 */
	protected ResultActions submitMenus(String accessToken, long restaurantId, String itemsJson) throws Exception {
		return mockMvc.perform(multipart("/api/restaurants/{id}/menu-submissions", restaurantId)
				.file(TestImages.png(10, 10))
				.file(new MockMultipartFile("request", "", MediaType.APPLICATION_JSON_VALUE,
						("{\"items\": " + itemsJson + "}").getBytes(StandardCharsets.UTF_8)))
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	/** 메뉴 신청 후 신청 id */
	protected long submittedMenus(String accessToken, long restaurantId, String itemsJson) throws Exception {
		String body = submitMenus(accessToken, restaurantId, itemsJson).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	/** 신청한 메뉴를 모두 승인한다. */
	protected ResultActions approveAllMenus(String adminToken, long submissionId) throws Exception {
		List<Long> itemIds = jdbc.queryForList("SELECT id FROM menu_submission_item WHERE submission_id = ?", Long.class,
				submissionId);
		return mockMvc.perform(post("/api/admin/menu-submissions/{id}/review", submissionId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"approvedItemIds\": " + itemIds + "}"));
	}

	/** 리뷰 작성 요청 본문. menuIds 는 JSON 배열 문자열(예: "[]"). */
	protected static String reviewJson(int rating, String content, String visitDate, String menuIds) {
		return "{\"rating\": %d, \"content\": \"%s\", \"visitDate\": \"%s\", \"menuIds\": %s}"
				.formatted(rating, content, visitDate, menuIds);
	}

	/** 오늘(서울 시간대의 서비스 시계) 날짜 */
	protected String today() {
		return LocalDate.now(clock.withZone(ZoneId.of("Asia/Seoul"))).toString();
	}

	protected static MockMultipartFile jsonPart(String json) {
		return new MockMultipartFile("request", "", MediaType.APPLICATION_JSON_VALUE,
				json.getBytes(StandardCharsets.UTF_8));
	}

	/** 영수증(receipt)을 붙여 리뷰를 쓴다. files 로 사진(photos)을 더 붙일 수 있다. */
	protected ResultActions writeReview(String accessToken, long restaurantId, String requestJson,
			MockMultipartFile... files) throws Exception {
		var request = multipart("/api/restaurants/{id}/reviews", restaurantId)
				.file(TestImages.png("receipt", 10, 10))
				.file(jsonPart(requestJson));
		for (MockMultipartFile file : files) {
			request.file(file);
		}
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	protected long writtenReview(String accessToken, long restaurantId, String requestJson) throws Exception {
		String body = writeReview(accessToken, restaurantId, requestJson).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	/** 리뷰 수정. files 로 새 영수증(receipt)·사진(photos)을 붙일 수 있다. */
	protected ResultActions editReview(String accessToken, long reviewId, String requestJson,
			MockMultipartFile... files) throws Exception {
		var request = multipart(HttpMethod.PUT, "/api/reviews/{id}", reviewId).file(jsonPart(requestJson));
		for (MockMultipartFile file : files) {
			request.file(file);
		}
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	/** 관리자 승인을 거친 것처럼 리뷰를 공개 상태로 바꾼다. */
	protected void approveReview(long reviewId) {
		jdbc.update("UPDATE review SET status = 'APPROVED' WHERE id = ?", reviewId);
		clearPersistenceContext();
	}

	/** password1 로 로그인해 받은 Access 토큰. */
	protected String accessTokenFor(String email) throws Exception {
		String body = login(email, "password1").andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	/** 공공데이터에서 가져온 한식 가게처럼 넣는다. */
	protected long insertRestaurant(String sourceId, String name, String categoryName, double lat, double lng) {
		return insertRestaurant(sourceId, name, categoryName, FoodGroup.KOREAN, lat, lng, false);
	}

	protected long insertRestaurant(String sourceId, String name, String categoryName, double lat, double lng,
			boolean hidden) {
		return insertRestaurant(sourceId, name, categoryName, FoodGroup.KOREAN, lat, lng, hidden);
	}

	protected long insertRestaurant(String sourceId, String name, FoodGroup group, double lat, double lng) {
		return insertRestaurant(sourceId, name, group.name(), group, lat, lng, false);
	}

	private long insertRestaurant(String sourceId, String name, String categoryName, FoodGroup group, double lat,
			double lng, boolean hidden) {
		Timestamp now = Timestamp.valueOf(LocalDateTime.now());
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
					INSERT INTO restaurant (source, source_id, name, food_group, category_name, address, road_address,
					                        lat, lng, hidden, created_at, updated_at)
					VALUES ('PUBLIC_DATA', ?, ?, ?, ?, '서울 중구 태평로1가 31', '서울 중구 세종대로 110', ?, ?, ?, ?, ?)
					""", Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, sourceId);
			ps.setString(2, name);
			ps.setString(3, group.name());
			ps.setString(4, categoryName);
			ps.setDouble(5, lat);
			ps.setDouble(6, lng);
			ps.setBoolean(7, hidden);
			ps.setTimestamp(8, now);
			ps.setTimestamp(9, now);
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	protected long insertMenu(long restaurantId, String name, Integer price) {
		return insertMenu(restaurantId, name, price, false, false);
	}

	protected long insertMenu(long restaurantId, String name, Integer price, boolean hidden, boolean deleted) {
		Timestamp now = Timestamp.valueOf(LocalDateTime.now());
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
					INSERT INTO menu (restaurant_id, name, price, hidden, deleted_at, created_at, updated_at)
					VALUES (?, ?, ?, ?, ?, ?, ?)
					""", Statement.RETURN_GENERATED_KEYS);
			ps.setLong(1, restaurantId);
			ps.setString(2, name);
			ps.setObject(3, price);
			ps.setBoolean(4, hidden);
			ps.setTimestamp(5, deleted ? now : null);
			ps.setTimestamp(6, now);
			ps.setTimestamp(7, now);
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	/** 가입 절차 없이 활동 중인 일반 회원(약관 동의함)을 넣는다(여러 명이 필요한 테스트용). */
	protected long insertUser(String nickname) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
					INSERT INTO users (nickname, role, status, terms_agreed_at, terms_version, created_at, updated_at)
					VALUES (?, 'USER', 'ACTIVE', NOW(6), ?, NOW(6), NOW(6))
					""", Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, nickname);
			ps.setString(2, TermsVersion.CURRENT);
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	protected String tokenOf(long userId) {
		return jwtProvider.createAccessToken(userId, Role.USER);
	}

	/**
	 * 실제로 커밋하는 테스트(@Transactional(propagation = NOT_SUPPORTED))가 끝난 뒤 모든 데이터를 지운다.
	 * 외래키 검사를 끄는 설정은 연결마다 따로라서 한 연결 안에서 처리한다.
	 */
	protected void truncateAllTables() {
		jdbc.execute((ConnectionCallback<Void>) connection -> {
			List<String> tables = new ArrayList<>();
			try (Statement statement = connection.createStatement()) {
				try (ResultSet rows = statement.executeQuery("SELECT table_name FROM information_schema.tables"
						+ " WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'"
						+ " AND table_name <> 'flyway_schema_history'")) {
					while (rows.next()) {
						tables.add(rows.getString(1));
					}
				}
				statement.execute("SET FOREIGN_KEY_CHECKS = 0");
				for (String table : tables) {
					statement.execute("TRUNCATE TABLE `" + table + "`");
				}
				statement.execute("SET FOREIGN_KEY_CHECKS = 1");
			}
			return null;
		});
	}

}
