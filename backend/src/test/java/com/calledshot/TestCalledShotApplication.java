package com.calledshot;

import org.springframework.boot.SpringApplication;

public class TestCalledShotApplication {

	public static void main(String[] args) {
		SpringApplication.from(CalledShotApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
