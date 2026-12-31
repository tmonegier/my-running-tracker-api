package com.tmonegier.runningtracker.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/** Lets a request through only if it carries the API key. Without a configured key, none do. */
class ApiKeyInterceptor implements HandlerInterceptor {

	private static final String PREFIX = "Bearer ";

	private final byte[] key;

	ApiKeyInterceptor(String key) {
		this.key = key.strip().getBytes(StandardCharsets.UTF_8);
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (key.length == 0) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The server has no API key configured.");
		}
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(PREFIX) || !MessageDigest.isEqual(key,
				header.substring(PREFIX.length()).getBytes(StandardCharsets.UTF_8))) {
			response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or wrong API key.");
		}
		return true;
	}

}
