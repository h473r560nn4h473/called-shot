package com.calledshot.support;

import java.util.ArrayList;
import java.util.List;

import com.calledshot.mail.MailService;

/** 테스트용 메일 구현. 실제로 보내지 않고 보낸 메일을 모아 두어서 테스트가 내용(인증코드 등)을 꺼내 볼 수 있다. */
public class RecordingMailService implements MailService {

	public record SentMail(String to, String subject, String body) {
	}

	private final List<SentMail> sent = new ArrayList<>();

	@Override
	public synchronized void send(String to, String subject, String body) {
		sent.add(new SentMail(to, subject, body));
	}

	public synchronized List<SentMail> sentTo(String to) {
		return sent.stream().filter(mail -> mail.to().equals(to)).toList();
	}

	public synchronized void clear() {
		sent.clear();
	}

}
