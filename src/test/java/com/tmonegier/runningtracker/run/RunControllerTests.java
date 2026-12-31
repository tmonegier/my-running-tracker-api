package com.tmonegier.runningtracker.run;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.tmonegier.runningtracker.TestAuth;
import com.tmonegier.runningtracker.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestDatabase.class, TestAuth.class })
class RunControllerTests {

	private static final String FINISH = """
			{"pointCount":%d,"durationMs":330000,"distanceM":1010.5,"bestKmMs":325000,"hasGap":true,
			 "splits":[{"distanceM":1000,"durationMs":326000},{"distanceM":10.5,"durationMs":4000}]}""";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient db;

	@Autowired
	private TestAuth auth;

	private final UUID me = UUID.randomUUID();

	private final UUID other = UUID.randomUUID();

	private final String id = UUID.randomUUID().toString();

	@BeforeEach
	void clear() {
		db.sql("DELETE FROM run").update();
	}

	@Test
	void recordsARunFromStartToHistory() {
		assertThat(create(id, "2026-12-31T07:00:00Z")).hasStatus(201)
			.bodyJson()
			.isLenientlyEqualTo("""
					{"id":"%s","status":"ONGOING","startedAt":"2026-12-31T07:00:00Z","pointCount":0,"bestKmMs":null}"""
				.formatted(id));

		assertThat(send(0, point(1000, 0), point(4000, 10))).hasStatus(200);
		assertThat(send(2, """
				{"lat":48.1,"lng":2.1,"t":9000,"d":25.5,"brk":true}""")).hasStatus(200)
			.bodyJson()
			.isLenientlyEqualTo("""
					{"status":"ONGOING","pointCount":3,"durationMs":9000,"distanceM":25.5}""");

		assertThat(get("/" + id + "/points?fromSeq=1")).bodyJson().isStrictlyEqualTo("""
				{"status":"ONGOING","fromSeq":1,"nextSeq":3,"pointCount":3,"points":[
				 {"lat":48.0,"lng":2.0,"t":4000,"d":10.0},
				 {"lat":48.1,"lng":2.1,"t":9000,"d":25.5,"brk":true}]}""");

		assertThat(post("/" + id + "/finish", FINISH.formatted(3))).hasStatus(200);
		assertThat(get("/" + id)).bodyJson().isStrictlyEqualTo("""
				{"id":"%s","status":"FINISHED","startedAt":"2026-12-31T07:00:00Z","durationMs":330000,
				 "distanceM":1010.5,"bestKmMs":325000,"hasGap":true,"pointCount":3,
				 "splits":[{"distanceM":1000.0,"durationMs":326000},{"distanceM":10.5,"durationMs":4000}]}"""
			.formatted(id));
	}

	@Test
	void listsHistoryNewestFirstByPage() {
		create(null, "2026-12-01T07:00:00Z");
		create(null, "2026-12-03T07:00:00Z");
		create(null, "2026-12-02T07:00:00Z");
		assertThat(get("?limit=2")).bodyJson().isLenientlyEqualTo("""
				{"total":3,"runs":[{"startedAt":"2026-12-03T07:00:00Z"},{"startedAt":"2026-12-02T07:00:00Z"}]}""");
		assertThat(get("?limit=2&offset=2")).bodyJson().isLenientlyEqualTo("""
				{"total":3,"runs":[{"startedAt":"2026-12-01T07:00:00Z"}]}""");
	}

	@Test
	void retriesChangeNothing() {
		create(id, "2026-12-31T07:00:00Z");
		assertThat(create(id, "2026-12-31T08:00:00Z")).hasStatus(200)
			.bodyJson()
			.extractingPath("$.startedAt")
			.isEqualTo("2026-12-31T07:00:00Z");

		send(0, point(1000, 0), point(4000, 10));
		send(2, point(9000, 25));
		// A late copy of the first batch does not turn the progress back.
		assertThat(send(0, point(1000, 0), point(4000, 10))).bodyJson().isLenientlyEqualTo("""
				{"pointCount":3,"durationMs":9000,"distanceM":25.0}""");

		assertThat(post("/" + id + "/finish", FINISH.formatted(3))).hasStatus(200);
		assertThat(post("/" + id + "/finish", FINISH.formatted(3))).hasStatus(200)
			.bodyJson()
			.extractingPath("$.splits")
			.asArray()
			.hasSize(2);
	}

	@Test
	void refusesToLosePoints() {
		create(id, "2026-12-31T07:00:00Z");
		send(0, point(1000, 0));
		assertThat(send(5, point(9000, 25))).hasStatus(409).bodyJson().extractingPath("$.pointCount").isEqualTo(1);
		assertThat(post("/" + id + "/finish", FINISH.formatted(2))).hasStatus(409);
		assertThat(get("/" + id)).bodyJson().extractingPath("$.status").isEqualTo("ONGOING");
	}

	@Test
	void finishingDropsPointsBeyondTheRunAndClosesIt() {
		create(id, "2026-12-31T07:00:00Z");
		send(0, point(1000, 0), point(4000, 10), point(9000, 25));
		post("/" + id + "/finish", FINISH.formatted(2));
		assertThat(get("/" + id + "/points")).bodyJson().extractingPath("$.points").asArray().hasSize(2);
		assertThat(send(2, point(9000, 25))).hasStatus(409);
	}

	@Test
	void deletesARunWithItsPoints() {
		create(id, "2026-12-31T07:00:00Z");
		send(0, point(1000, 0));
		assertThat(call(HttpMethod.DELETE, "/" + id, null, auth.token(me))).hasStatus(204);
		assertThat(call(HttpMethod.DELETE, "/" + id, null, auth.token(me))).hasStatus(404);
		assertThat(get("/" + id)).hasStatus(404);
		assertThat(db.sql("SELECT count(*) FROM track_point").query(Long.class).single()).isZero();
	}

	@Test
	void refusesInvalidInput() {
		create(id, "2026-12-31T07:00:00Z");
		assertThat(post("", "{}")).hasStatus(400);
		assertThat(send(0)).hasStatus(400);
		assertThat(send(0, "null")).hasStatus(400);
		assertThat(send(0, "{\"lat\":91,\"lng\":2,\"t\":0,\"d\":0}")).hasStatus(400);
		assertThat(send(0, "{\"lng\":2,\"t\":0,\"d\":0}")).hasStatus(400);
		assertThat(get("?limit=0")).hasStatus(400);
		assertThat(get("/not-an-id")).hasStatus(400);
		assertThat(send(0, point(0, 0))).hasStatus(200);
	}

	@Test
	void needsAValidToken() {
		assertThat(call(HttpMethod.GET, "", null, null)).hasStatus(401);
		assertThat(call(HttpMethod.GET, "", null, "wrong")).hasStatus(401);
		assertThat(call(HttpMethod.POST, "/" + id + "/points", "{}", null)).hasStatus(401);
		assertThat(call(HttpMethod.GET, "", null, auth.token(me.toString(), -60, auth.origin(), auth.key())))
			.hasStatus(401);
		assertThat(call(HttpMethod.GET, "", null, auth.token(me.toString(), 900, "https://elsewhere", auth.key())))
			.hasStatus(401);
		assertThat(call(HttpMethod.GET, "", null, auth.token("not-an-id", 900, auth.origin(), auth.key())))
			.hasStatus(401);
		// The right name for the key, but not the key.
		assertThat(call(HttpMethod.GET, "", null,
				auth.token(me.toString(), 900, auth.origin(), TestAuth.newKey())))
			.hasStatus(401);
		assertThat(get("")).hasStatus(200);
	}

	@Test
	void hidesTheRunsOfOthers() {
		create(id, "2026-12-31T07:00:00Z");
		send(0, point(1000, 0));
		String token = auth.token(other);
		assertThat(call(HttpMethod.GET, "", null, token)).bodyJson().extractingPath("$.total").isEqualTo(0);
		assertThat(call(HttpMethod.GET, "/" + id, null, token)).hasStatus(404);
		assertThat(call(HttpMethod.GET, "/" + id + "/points", null, token)).hasStatus(404);
		assertThat(call(HttpMethod.POST, "/" + id + "/points", "{\"fromSeq\":1,\"points\":[%s]}".formatted(point(2, 2)),
				token))
			.hasStatus(404);
		assertThat(call(HttpMethod.POST, "/" + id + "/finish", FINISH.formatted(1), token)).hasStatus(404);
		assertThat(call(HttpMethod.DELETE, "/" + id, null, token)).hasStatus(404);
		assertThat(call(HttpMethod.POST, "", "{\"id\":\"%s\",\"startedAt\":\"2026-12-31T07:00:00Z\"}".formatted(id),
				token))
			.hasStatus(403);
		assertThat(get("/" + id)).bodyJson().extractingPath("$.pointCount").isEqualTo(1);
	}

	@Test
	void givesARunWithoutAnOwnerToWhoSendsItAgain() {
		db.sql("INSERT INTO run (id, status, started_at) VALUES (?, 'FINISHED', now())").param(UUID.fromString(id)).update();
		assertThat(get("")).bodyJson().extractingPath("$.total").isEqualTo(0);
		assertThat(get("/" + id)).hasStatus(404);
		assertThat(create(id, "2026-12-31T07:00:00Z")).hasStatus(200)
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("FINISHED");
		assertThat(get("")).bodyJson().extractingPath("$.total").isEqualTo(1);
	}

	@Test
	void deletesARunWithoutAnOwner() {
		db.sql("INSERT INTO run (id, started_at) VALUES (?, now())").param(UUID.fromString(id)).update();
		assertThat(call(HttpMethod.DELETE, "/" + id, null, auth.token(me))).hasStatus(204);
		assertThat(db.sql("SELECT count(*) FROM run").query(Long.class).single()).isZero();
	}

	private MvcTestResult create(String id, String startedAt) {
		return post("", "{%s\"startedAt\":\"%s\"}".formatted(id == null ? "" : "\"id\":\"" + id + "\",", startedAt));
	}

	private MvcTestResult send(int fromSeq, String... points) {
		return post("/" + id + "/points",
				"{\"fromSeq\":%d,\"points\":[%s]}".formatted(fromSeq, String.join(",", points)));
	}

	private static String point(int t, int d) {
		return "{\"lat\":48,\"lng\":2,\"t\":%d,\"d\":%d}".formatted(t, d);
	}

	private MvcTestResult get(String path) {
		return call(HttpMethod.GET, path, null, auth.token(me));
	}

	private MvcTestResult post(String path, String body) {
		return call(HttpMethod.POST, path, body, auth.token(me));
	}

	private MvcTestResult call(HttpMethod method, String path, String body, String token) {
		var request = mvc.method(method).uri("/api/runs" + path);
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return request.exchange();
	}

}
