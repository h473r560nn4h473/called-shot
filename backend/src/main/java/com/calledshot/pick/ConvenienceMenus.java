package com.calledshot.pick;

import java.util.List;
import java.util.random.RandomGenerator;

/** 편의점을 뽑았을 때 메뉴 대신 내주는 흔한 상품 종류. */
public final class ConvenienceMenus {

	public static final List<String> NAMES = List.of("도시락", "김밥", "삼각김밥", "샌드위치", "햄버거", "컵라면", "샐러드");

	private ConvenienceMenus() {
	}

	public static String pick(RandomGenerator random) {
		return NAMES.get(random.nextInt(NAMES.size()));
	}

}
