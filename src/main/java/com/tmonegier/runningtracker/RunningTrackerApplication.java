package com.tmonegier.runningtracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ImportRuntimeHints;

@SpringBootApplication
@ImportRuntimeHints(NativeHints.class)
public class RunningTrackerApplication {

	public static void main(String[] args) {
		SpringApplication.run(RunningTrackerApplication.class, args);
	}

}
