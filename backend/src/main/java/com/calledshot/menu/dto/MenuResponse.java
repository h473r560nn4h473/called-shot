package com.calledshot.menu.dto;

import com.calledshot.menu.Menu;

public record MenuResponse(Long id, String name, Integer price) {

	public static MenuResponse from(Menu menu) {
		return new MenuResponse(menu.getId(), menu.getName(), menu.getPrice());
	}

}
