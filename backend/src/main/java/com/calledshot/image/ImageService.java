package com.calledshot.image;

import java.io.IOException;
import java.io.UncheckedIOException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/**
 * 이미지 저장·삭제. 파일과 DB 행이 어긋나지 않도록 파일 작업을 트랜잭션 결과에 맞춘다.
 * 저장한 파일은 롤백되면 지우고 지울 파일은 커밋된 뒤에 지운다.
 */
@Service
@RequiredArgsConstructor
public class ImageService {

	public static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

	private final ImageProcessor imageProcessor;
	private final ImageStorage imageStorage;
	private final ImageRepository imageRepository;

	@Transactional
	public Image store(MultipartFile file, ImagePurpose purpose, Long uploaderId, int maxEdge) {
		if (file.getSize() > MAX_FILE_BYTES) {
			throw new BusinessException(ErrorCode.IMAGE_TOO_LARGE);
		}
		ProcessedImage processed = imageProcessor.process(bytesOf(file), maxEdge);
		String storedPath = imageStorage.save(purpose, processed.extension(), processed.bytes());
		afterRollback(() -> imageStorage.delete(purpose, storedPath));
		return imageRepository.save(Image.of(uploaderId, purpose, storedPath, processed));
	}

	/** 비공개 이미지(영수증)를 내려줄 때 쓴다. 권한 확인은 부르는 쪽 책임이다. */
	public byte[] read(Image image) {
		return imageStorage.read(image.getPurpose(), image.getStoredPath());
	}

	@Transactional
	public void delete(Image image) {
		imageRepository.delete(image);
		String storedPath = image.getStoredPath();
		ImagePurpose purpose = image.getPurpose();
		afterCommit(() -> imageStorage.delete(purpose, storedPath));
	}

	private byte[] bytesOf(MultipartFile file) {
		try {
			return file.getBytes();
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private void afterCommit(Runnable action) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				action.run();
			}
		});
	}

	private void afterRollback(Runnable action) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == STATUS_ROLLED_BACK) {
					action.run();
				}
			}
		});
	}

}
