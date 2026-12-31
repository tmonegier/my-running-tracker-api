package com.tmonegier.runningtracker;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.sun.net.httpserver.HttpServer;
import org.jose4j.jwk.JsonWebKey.OutputControlLevel;
import org.jose4j.jwk.JsonWebKeySet;
import org.jose4j.jwk.OctetKeyPairJsonWebKey;
import org.jose4j.jwk.OkpJwkGenerator;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.NumericDate;
import org.jose4j.lang.JoseException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/** Stands in for Neon Auth: publishes a key and signs tokens with it. */
@TestConfiguration(proxyBeanMethods = false)
public class TestAuth {

	private final OctetKeyPairJsonWebKey key = newKey();

	private final HttpServer server;

	public TestAuth() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		byte[] keys = new JsonWebKeySet(key).toJson(OutputControlLevel.PUBLIC_ONLY).getBytes(StandardCharsets.UTF_8);
		server.createContext("/db/auth/.well-known/jwks.json", exchange -> {
			exchange.sendResponseHeaders(200, keys.length);
			exchange.getResponseBody().write(keys);
			exchange.close();
		});
		server.start();
	}

	@Bean
	DynamicPropertyRegistrar authProperties() {
		return registry -> registry.add("app.auth-url", () -> origin() + "/db/auth");
	}

	public String origin() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	public OctetKeyPairJsonWebKey key() {
		return key;
	}

	public static OctetKeyPairJsonWebKey newKey() {
		try {
			OctetKeyPairJsonWebKey key = OkpJwkGenerator.generateJwk(OctetKeyPairJsonWebKey.SUBTYPE_ED25519);
			key.setKeyId("test");
			return key;
		}
		catch (JoseException ex) {
			throw new IllegalStateException(ex);
		}
	}

	public String token(UUID userId) {
		return token(userId.toString(), 900, origin(), key);
	}

	public String token(String subject, int validSeconds, String issuer, OctetKeyPairJsonWebKey signingKey) {
		JwtClaims claims = new JwtClaims();
		claims.setSubject(subject);
		claims.setIssuer(issuer);
		claims.setAudience(issuer);
		NumericDate end = NumericDate.now();
		end.addSeconds(validSeconds);
		claims.setExpirationTime(end);
		JsonWebSignature signature = new JsonWebSignature();
		signature.setPayload(claims.toJson());
		signature.setKey(signingKey.getPrivateKey());
		signature.setKeyIdHeaderValue(signingKey.getKeyId());
		signature.setAlgorithmHeaderValue(AlgorithmIdentifiers.EDDSA);
		try {
			return signature.getCompactSerialization();
		}
		catch (JoseException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
