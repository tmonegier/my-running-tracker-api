package com.tmonegier.runningtracker.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.UUID;

import com.tmonegier.runningtracker.TestAuth;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtException;

class NeonAuthJwtDecoderTests {

	/** A BadJwtException would give a 401, and make the app ask to sign in again. */
	@Test
	void doesNotBlameTheTokenWhenTheKeysCannotBeFetched() throws Exception {
		String token = new TestAuth().token(UUID.randomUUID());
		assertThatThrownBy(() -> new NeonAuthJwtDecoder(URI.create("http://localhost:1/auth")).decode(token))
			.isInstanceOf(JwtException.class)
			.isNotInstanceOf(BadJwtException.class)
			.hasMessageNotContaining(token);
	}

}
