package com.nourish;

import org.springframework.boot.SpringApplication;

public class TestNourishApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(NourishApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
