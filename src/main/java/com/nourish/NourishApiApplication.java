package com.nourish;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan // find records marked @ConfigurationProperties and fill them
public class NourishApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(NourishApiApplication.class, args);
	}

}
