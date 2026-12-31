package com.tmonegier.runningtracker.security;

import java.util.List;
import java.util.UUID;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Fills the parameters marked with {@link UserId}. An expression in {@code @AuthenticationPrincipal}
 * would do the same with reflection, which GraalVM needs to be told about.
 */
@Component
class UserIdResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
		resolvers.add(this);
	}

	@Override
	public boolean supportsParameter(MethodParameter parameter) {
		return parameter.hasParameterAnnotation(UserId.class);
	}

	/** The name of the user is the subject of the token, which {@link NeonAuthJwtDecoder} has checked. */
	@Override
	public UUID resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest request,
			WebDataBinderFactory binderFactory) {
		return UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
	}

}
