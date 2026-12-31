package com.tmonegier.runningtracker.hello;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tmonegier.runningtracker.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabase.class)
class HelloControllerTests {

	@Autowired
	private MockMvc mvc;

	@Test
	void saysHello() throws Exception {
		mvc.perform(get("/api/hello"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Hello, world!"));
	}

	@Test
	void keepsRunsClosedWithoutAConfiguredKey() throws Exception {
		mvc.perform(get("/api/runs").header("Authorization", "Bearer ")).andExpect(status().isServiceUnavailable());
	}

}
