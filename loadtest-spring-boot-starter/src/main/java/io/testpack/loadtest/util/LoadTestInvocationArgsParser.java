package io.testpack.loadtest.util;

import java.lang.reflect.Method;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class LoadTestInvocationArgsParser {

	private LoadTestInvocationArgsParser() {
	}

	public static Object[] parse(ObjectMapper mapper, Method method, String json) throws Exception {
		if (method.getParameterCount() == 0) {
			return new Object[0];
		}
		if (json == null || json.isBlank()) {
			throw new IllegalArgumentException(
					"invokeArgsJson is required for " + method.getDeclaringClass().getSimpleName() + "#" + method.getName());
		}
		JsonNode arr = mapper.readTree(json);
		if (!arr.isArray()) {
			throw new IllegalArgumentException("invokeArgsJson must be a JSON array for " + method.getName());
		}
		Class<?>[] params = method.getParameterTypes();
		if (arr.size() != params.length) {
			throw new IllegalArgumentException("invokeArgsJson has " + arr.size() + " elements but method has "
					+ params.length + " parameters: " + method.getName());
		}
		Object[] out = new Object[params.length];
		for (int i = 0; i < params.length; i++) {
			out[i] = mapper.treeToValue(arr.get(i), params[i]);
		}
		return out;
	}
}
