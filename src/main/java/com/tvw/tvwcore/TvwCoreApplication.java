package com.tvw.tvwcore;

import com.tvw.tvwcore.engine.TVWengine;
import com.tvw.tvwcore.persistence.AOFLogger;
import com.tvw.tvwcore.persistence.SnapshotManager;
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
	public TVWengine tvwEngine() {
		return new TVWengine();
	}

	@Bean
	CommandLineRunner init(VolatileStoreService service, TVWengine engine) {
		return args -> {

			long offset = SnapshotManager.loadSnapshot(engine);
			AOFLogger.replayFromOffset(offset, service);

			service.startCleanup();
		};
	}

}
