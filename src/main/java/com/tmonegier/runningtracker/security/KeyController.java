package com.tmonegier.runningtracker.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class KeyController {

	/** Lets a client check its key. A wrong one never gets here: see {@link ApiKeyInterceptor}. */
	@GetMapping("/api/key")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void check() {
	}

}
