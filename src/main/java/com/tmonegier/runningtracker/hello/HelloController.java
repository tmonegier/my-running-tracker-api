package com.tmonegier.runningtracker.hello;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HelloController {

	@GetMapping("/api/hello")
	Greeting hello() {
		return new Greeting("Hello, world!");
	}

	record Greeting(String message) {
	}

}
