package com.calledshot.post.dto;

import com.calledshot.image.Image;

/** 에디터에 넣을 이미지 주소. */
public record PostImageResponse(Long id, String url) {

	public static PostImageResponse from(Image image) {
		return new PostImageResponse(image.getId(), image.url());
	}

}
