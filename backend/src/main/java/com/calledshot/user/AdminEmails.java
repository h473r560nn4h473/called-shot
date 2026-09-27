package com.calledshot.user;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.calledshot.global.config.AppProperties;

/**
 * 관리자 명단. 관리자는 화면에서 정하지 않고 서버 설정(ADMIN_EMAILS)으로만 정한다.
 * 관리자 계정을 하나 빼앗겨도 그 계정으로 다른 관리자를 만들 수 없게 하기 위해서다.
 */
@Component
public class AdminEmails {

	private final Set<String> emails;

	public AdminEmails(AppProperties properties) {
		List<String> configured = Objects.requireNonNullElse(properties.adminEmails(), List.of());
		this.emails = configured.stream()
				.filter(email -> email != null && !email.isBlank())
				.map(UserService::normalizeEmail)
				.collect(Collectors.toUnmodifiableSet());
	}

	/** email 은 정규화된 주소(가입 때 저장한 형태). */
	public boolean contains(String email) {
		return email != null && emails.contains(email);
	}

	public Set<String> all() {
		return emails;
	}

}
