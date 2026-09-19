package com.calledshot.menu;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 메뉴 이름 다루기. 저장은 앞뒤 공백을 지우고 연속 공백을 한 칸으로 줄인 이름으로 하고
 * 같은 메뉴인지는 공백을 모두 빼고 대소문자를 무시해 비교한다("김치 찌개" = "김치찌개"이고 "Pasta" = "pasta").
 * DB에서도 같은 기준의 생성 컬럼(menu.name_key)에 UNIQUE 를 걸어 둔다.
 */
public final class MenuNames {

	/** 공백으로 보는 문자: 일반 공백·탭·줄바꿈과 유니코드 공백(줄 없는 공백 NBSP·전각 공백 등)과 폭 없는 공백. */
	private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}\\u200B]+");

	private MenuNames() {
	}

	/** 연속 공백을 일반 공백 한 칸으로 바꾸고 앞뒤 공백을 지운다. DB의 name_key 는 이 일반 공백만 빼므로 둘이 맞아떨어진다. */
	public static String normalize(String name) {
		return SPACES.matcher(name).replaceAll(" ").strip();
	}

	public static String key(String name) {
		return SPACES.matcher(name).replaceAll("").toLowerCase(Locale.ROOT);
	}

}
