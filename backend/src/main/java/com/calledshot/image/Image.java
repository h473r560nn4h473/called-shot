package com.calledshot.image;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 저장된 이미지 한 장. 파일은 업로드 폴더에 두고 여기에는 그 위치(stored_path)만 기록한다.
 * target_id 는 이미지가 붙은 대상(리뷰·게시글 등)의 id. 프로필 사진은 회원 쪽에서 이 이미지를 가리키므로 비워 둔다.
 */
@Getter
@Entity
@Table(name = "image")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Image {

	public static final String URL_PREFIX = "/uploads/";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "uploader_id", nullable = false)
	private Long uploaderId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ImagePurpose purpose;

	@Column(name = "target_id")
	private Long targetId;

	@Column(name = "stored_path", nullable = false, unique = true)
	private String storedPath;

	/** 작은 사본의 위치. 만들지 않았으면(작은 사진이거나 사본을 쓰지 않는 용도) null */
	@Column(name = "thumb_path")
	private String thumbPath;

	@Column(name = "content_type", nullable = false, length = 30)
	private String contentType;

	@Column(name = "size_bytes", nullable = false)
	private int sizeBytes;

	@Column(nullable = false)
	private int width;

	@Column(nullable = false)
	private int height;

	@Column(name = "sort_order")
	private Integer sortOrder;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public static Image of(Long uploaderId, ImagePurpose purpose, String storedPath, String thumbPath,
			ProcessedImage processed) {
		Image image = new Image();
		image.uploaderId = uploaderId;
		image.purpose = purpose;
		image.storedPath = storedPath;
		image.thumbPath = thumbPath;
		image.contentType = processed.contentType();
		image.sizeBytes = processed.bytes().length;
		image.width = processed.width();
		image.height = processed.height();
		return image;
	}

	public void attachTo(Long targetId) {
		this.targetId = targetId;
	}

	/** 여러 장이 한 대상에 붙을 때(리뷰 사진) 보여 줄 순서도 함께 정한다. */
	public void attachTo(Long targetId, int sortOrder) {
		this.targetId = targetId;
		this.sortOrder = sortOrder;
	}

	/** 브라우저가 이미지를 받아 가는 주소. 비공개 이미지(영수증)는 공개 주소가 없다. */
	public String url() {
		if (purpose.isPrivateFile()) {
			throw new IllegalStateException("비공개 이미지에는 공개 주소가 없습니다");
		}
		return URL_PREFIX + storedPath;
	}

	/** 작은 칸에 쓸 주소. 작은 사본이 없으면 원본 주소다. */
	public String thumbUrl() {
		return thumbPath == null ? url() : URL_PREFIX + thumbPath;
	}

}
