package com.calledshot.post;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/**
 * 게시글 본문(에디터가 만든 HTML)을 저장해도 안전한 형태로 바꾼다. 허용 목록에 있는 것만 남기고 나머지는 지운다.
 *
 * <ul>
 *   <li>태그: 문단·줄바꿈·굵게·기울임·목록·링크·이미지(에디터 툴바에 있는 것)</li>
 *   <li>링크: http·https 만. 새 창으로 열고 이 사이트 주소를 넘기지 않는다(rel).</li>
 *   <li>이미지: 이 서비스에 올린 게시글 이미지(/uploads/post/파일)만. 외부 이미지는 보는 사람의 IP를
 *       남의 서버로 보내는 추적 수단이 될 수 있어 지운다.</li>
 * </ul>
 * style·on* 속성·script 같은 나머지는 모두 사라진다.
 */
@Component
public class HtmlSanitizer {

	/** 남길 수 있는 이미지 주소. 파일 이름은 저장할 때 무작위로 지은 것(영문·숫자·하이픈)뿐이다. */
	private static final Pattern POST_IMAGE = Pattern.compile("^/uploads/(post/[A-Za-z0-9-]+\\.(?:jpg|png))$");

	private static final Safelist SAFELIST = new Safelist()
			.addTags("p", "br", "strong", "em", "ul", "ol", "li", "a", "img")
			.addAttributes("a", "href")
			.addProtocols("a", "href", "http", "https")
			.addEnforcedAttribute("a", "target", "_blank")
			.addEnforcedAttribute("a", "rel", "nofollow noopener noreferrer")
			.addAttributes("img", "src");

	/**
	 * html: 저장할 HTML. text: 태그를 뺀 글자(검색용). imagePaths: 본문에 남은 이미지의 저장 경로(post/파일)
	 */
	public record Result(String html, String text, List<String> imagePaths) {
	}

	public Result sanitize(String html) {
		return sanitize(html, path -> true);
	}

	/** allowImage 가 받아들이지 않는 이미지(남이 올렸거나 다른 글에 붙은 것 등)도 지운다. */
	public Result sanitize(String html, Predicate<String> allowImage) {
		Document.OutputSettings output = new Document.OutputSettings().prettyPrint(false);
		Document document = Jsoup.parseBodyFragment(Jsoup.clean(html, "", SAFELIST, output));
		document.outputSettings(output);

		List<String> imagePaths = new ArrayList<>();
		for (Element image : document.select("img")) {
			Matcher matcher = POST_IMAGE.matcher(image.attr("src"));
			if (matcher.matches() && allowImage.test(matcher.group(1))) {
				imagePaths.add(matcher.group(1));
			}
			else {
				image.remove();
			}
		}
		// 허용하지 않는 주소(javascript: 등)여서 href 가 빠진 링크는 글자만 남긴다.
		document.select("a:not([href])").forEach(Element::unwrap);
		return new Result(document.body().html(), document.body().text(), imagePaths);
	}

}
