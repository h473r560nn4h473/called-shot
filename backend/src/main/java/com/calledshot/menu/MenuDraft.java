package com.calledshot.menu;

/** 등록하려는 메뉴 하나(이름은 MenuNames.normalize 를 거친 값). */
public record MenuDraft(String name, Integer price) {
}
