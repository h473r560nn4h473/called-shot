package com.calledshot.publicdata;

import java.time.Duration;

import org.springframework.stereotype.Component;

/** 다시 부르기 전에 잠깐 쉰다. 테스트에서 실제로 기다리지 않도록 따로 뺐다. */
@Component
public class Sleeper {

	public void sleep(Duration duration) {
		try {
			Thread.sleep(duration);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

}
