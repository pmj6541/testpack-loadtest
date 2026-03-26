package io.testpack.loadtest.registry;

import java.lang.reflect.Method;

import io.testpack.loadtest.model.HttpMethodHint;

public record RegisteredScenario(
		String id,
		String name,
		String beanName,
		Method method,
		boolean required,
		HttpMethodHint httpMethod,
		String path,
		String absoluteUrl,
		boolean serviceLayer,
		String invokeArgsJson,
		String bodyJson,
		String bodyContentType
) {
}
