package com.calledshot.menu;

import java.util.Locale;

/**
 * 메뉴 이름 다루기. 저장은 앞뒤 공백을 지우고 연속 공백을 한 칸으로 줄인 이름으로 하고
 * 같은 메뉴인지는 공백을 모두 빼고 대소문자를 무시해 비교한다("김치 찌개" = "김치찌개"이고 "Pasta" = "pasta").
 * DB에서도 같은 기준의 생성 컬럼(menu.name_key)에 UNIQUE 를 걸어 둔다.
 */
public final class MenuNames {

	private MenuNames() {
	}

	public static String normalize(String name) {
		return name.strip().replaceAll("\s+", " ");
	}

	public static String key(String name) {
		return name.replaceAll("\s+", "").toLowerCase(Locale.ROOT);
	}

}
