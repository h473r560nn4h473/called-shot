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

	/**
	 * 올라온 사진을 펼쳐 줄이고 다시 인코딩한다. 무겁고 처리 자리를 최대 10초 기다릴 수도 있는데 DB 는 쓰지 않으므로
	 * 트랜잭션 밖에서 불러 그동안 DB 연결을 잡지 않게 한다. 저장은 store 로 따로 한다.
	 */
	public ProcessedImage prepare(MultipartFile file, int maxEdge) {
		return prepare(file, maxEdge, 0);
	}

	/** thumbEdge 가 0 보다 크면 작은 칸에 보여 줄 작은 사본도 만든다(ImageProcessor 참고). */
	public ProcessedImage prepare(MultipartFile file, int maxEdge, int thumbEdge) {
		if (file.getSize() > MAX_FILE_BYTES) {
			throw new BusinessException(ErrorCode.IMAGE_TOO_LARGE);
		}
		return imageProcessor.process(bytesOf(file), maxEdge, thumbEdge);
	}

	@Transactional
	public Image store(ProcessedImage processed, ImagePurpose purpose, Long uploaderId) {
		String storedPath = imageStorage.save(purpose, processed.extension(), processed.bytes());
		afterRollback(() -> imageStorage.delete(purpose, storedPath));
		String thumbPath = null;
		if (processed.thumbBytes() != null) {
			String savedThumb = imageStorage.save(purpose, processed.extension(), processed.thumbBytes());
			afterRollback(() -> imageStorage.delete(purpose, savedThumb));
			thumbPath = savedThumb;
		}
		return imageRepository.save(Image.of(uploaderId, purpose, storedPath, thumbPath, processed));
	}

	/** 비공개 이미지(영수증)를 내려줄 때 쓴다. 권한 확인은 부르는 쪽 책임이다. */
	public byte[] read(Image image) {
		return imageStorage.read(image.getPurpose(), image.getStoredPath());
	}

	@Transactional
	public void delete(Image image) {
		imageRepository.delete(image);
		String storedPath = image.getStoredPath();
		String thumbPath = image.getThumbPath();
		ImagePurpose purpose = image.getPurpose();
		afterCommit(() -> {
			imageStorage.delete(purpose, storedPath);
			if (thumbPath != null) {
				imageStorage.delete(purpose, thumbPath);
			}
		});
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
