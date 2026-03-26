package io.testpack.loadtest.model;

public record ScenarioSummary(
		String id,
		String name,
		String declaringClass,
		String methodName,
		boolean required,
		HttpMethodHint httpMethod,
		String path,
		String absoluteUrl,
		boolean serviceLayer,
		boolean httpCapable
) {
}
