package com.tmonegier.runningtracker.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration implements WebMvcConfigurer {

	private final String apiKey;

	SecurityConfiguration(@Value("${app.api-key}") String apiKey) {
		this.apiKey = apiKey;
	}

	/** Everything needs the key unless it is listed here as public. */
	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new ApiKeyInterceptor(apiKey))
			.addPathPatterns("/api/**")
			.excludePathPatterns("/api/hello");
	}

}
