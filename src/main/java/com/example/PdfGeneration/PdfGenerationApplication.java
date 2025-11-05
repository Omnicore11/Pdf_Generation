package com.example.PdfGeneration;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})

public class PdfGenerationApplication {

	public static void main(String[] args) {
		SpringApplication.run(PdfGenerationApplication.class, args);
	}

}
