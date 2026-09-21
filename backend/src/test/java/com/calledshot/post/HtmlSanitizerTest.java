package com.calledshot.post;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HtmlSanitizerTest {

	private final HtmlSanitizer sanitizer = new HtmlSanitizer();

	private String clean(String html) {
		return sanitizer.sanitize(html).html();
	}

	@Test
	void keepsToolbarTags() {
		String html = "<p><strong>굵게</strong> <em>기울임</em><br></p><ul><li>하나</li></ul><ol><li>둘</li></ol>";

		assertThat(clean(html)).isEqualTo(html);
	}

	@Test
	void stripsScriptsStylesAndEventHandlers() {
		String cleaned = clean("<p onclick=\"alert(1)\" style=\"color:red\">안녕</p><script>alert(1)</script>"
				+ "<img src=\"/uploads/post/a.jpg\" onerror=\"alert(1)\"><iframe src=\"https://evil.test\"></iframe>");

		assertThat(cleaned).doesNotContain("onclick", "style", "script", "onerror", "iframe", "alert")
				.contains("<p>안녕</p>", "<img src=\"/uploads/post/a.jpg\">");
	}

	@Test
	void dropsJavascriptLinksButKeepsText() {
		assertThat(clean("<p><a href=\"javascript:alert(1)\">눌러</a></p>")).isEqualTo("<p>눌러</p>");
	}

	@Test
	void linksOpenInNewTabWithoutReferrer() {
		assertThat(clean("<p><a href=\"https://calledshot.test/x\">링크</a></p>"))
				.isEqualTo("<p><a href=\"https://calledshot.test/x\" rel=\"nofollow noopener noreferrer\" target=\"_blank\">"
						+ "링크</a></p>");
	}

	@Test
	void dropsExternalDataAndOtherFolderImages() {
		String cleaned = clean("<p>사진</p><img src=\"https://tracker.test/pixel.png\">"
				+ "<img src=\"data:image/png;base64,AA\"><img src=\"/uploads/post/../receipt/x.jpg\">"
				+ "<img src=\"//evil.test/x.jpg\"><img src=\"/uploads/profile/x.jpg\">");

		assertThat(cleaned).isEqualTo("<p>사진</p>");
	}

	@Test
	void extractsPlainTextAndImagePaths() {
		HtmlSanitizer.Result result = sanitizer.sanitize(
				"<p>김치<strong>찌개</strong></p><img src=\"/uploads/post/abc-1.jpg\"><p>맛집</p>");

		assertThat(result.text()).isEqualTo("김치찌개 맛집");
		assertThat(result.imagePaths()).containsExactly("post/abc-1.jpg");
	}

}
