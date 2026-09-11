package com.calledshot.auth.verification;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

	Optional<EmailVerification> findTopByEmailAndPurposeOrderByIdDesc(String email, VerificationPurpose purpose);

	Optional<EmailVerification> findByTokenHash(String tokenHash);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("DELETE FROM EmailVerification v WHERE v.email = :email AND v.purpose = :purpose")
	void deleteByEmailAndPurpose(String email, VerificationPurpose purpose);

}
