package com.tmonegier.runningtracker.security;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;

import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jwa.AlgorithmConstraints.ConstraintType;
import org.jose4j.jwk.HttpsJwks;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.MalformedClaimException;
import org.jose4j.jwt.consumer.InvalidJwtException;
import org.jose4j.jwt.consumer.JwtConsumer;
import org.jose4j.jwt.consumer.JwtConsumerBuilder;
import org.jose4j.jwt.consumer.JwtContext;
import org.jose4j.keys.resolvers.HttpsJwksVerificationKeyResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

/**
 * Checks the tokens that Neon Auth gives to signed-in users, with the public keys it publishes.
 * Neon Auth signs with Ed25519, which the decoder of Spring Security does not support.
 */
@Component
class NeonAuthJwtDecoder implements JwtDecoder {

	private final JwtConsumer consumer;

	NeonAuthJwtDecoder(@Value("${app.auth-url}") URI authUrl) {
		// Neon Auth names itself by the origin of its address, without the path.
		String origin = authUrl.getScheme() + "://" + authUrl.getRawAuthority();
		// Keeps the keys, and fetches them again when a token names a new one.
		HttpsJwks keys = new HttpsJwks(authUrl + "/.well-known/jwks.json");
		this.consumer = new JwtConsumerBuilder().setVerificationKeyResolver(new HttpsJwksVerificationKeyResolver(keys))
			.setJwsAlgorithmConstraints(new AlgorithmConstraints(ConstraintType.PERMIT, AlgorithmIdentifiers.EDDSA))
			.setExpectedIssuer(origin)
			.setExpectedAudience(origin)
			.setRequireExpirationTime()
			.setRequireSubject()
			.setAllowedClockSkewInSeconds(30)
			.build();
	}

	/**
	 * The subject of the result is always a valid user id.
	 * @throws BadJwtException if the token is not valid, which gives a 401
	 * @throws JwtException if the keys cannot be fetched, which is not the user's fault and gives a 500
	 */
	@Override
	public Jwt decode(String token) {
		try {
			JwtContext context = consumer.process(token);
			JwtClaims claims = context.getJwtClaims();
			UUID.fromString(claims.getSubject());
			JsonWebSignature signature = (JsonWebSignature) context.getJoseObjects().getFirst();
			return Jwt.withTokenValue(token)
				.header("alg", signature.getAlgorithmHeaderValue())
				.issuer(claims.getIssuer())
				.audience(claims.getAudience())
				.subject(claims.getSubject())
				.expiresAt(Instant.ofEpochSecond(claims.getExpirationTime().getValue()))
				.build();
		}
		catch (InvalidJwtException ex) {
			for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
				if (cause instanceof IOException) {
					// Not ex itself: its message contains the token, and this one is logged.
					throw new JwtException("The keys of Neon Auth cannot be fetched", cause);
				}
			}
			throw new BadJwtException("The token is not valid");
		}
		catch (MalformedClaimException | IllegalArgumentException ex) {
			throw new BadJwtException("The token is not valid");
		}
	}

}
