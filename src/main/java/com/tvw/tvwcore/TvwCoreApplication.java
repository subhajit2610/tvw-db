package com.tvw.tvwcore;

import com.tvw.tvwcore.service.VolatileStoreService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class TvwCoreApplication {

	public static void main(String[] args) {
		SpringApplication.run(TvwCoreApplication.class, args);
	}
	@Bean
	CommandLineRunner init(VolatileStoreService service) {
		return args -> {
			service.startCleanup();
		};
	}
}
