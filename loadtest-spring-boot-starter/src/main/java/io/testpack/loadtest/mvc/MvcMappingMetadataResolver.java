package io.testpack.loadtest.mvc;

import java.lang.reflect.Method;

import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import io.testpack.loadtest.model.HttpMethodHint;

/**
 * 동일 메서드에 붙은 Spring MVC 매핑({@link RequestMapping} 계열)에서 path·HTTP 메서드를 추출한다.
 */
public final class MvcMappingMetadataResolver {

	private MvcMappingMetadataResolver() {
	}

	public static Resolved resolve(Method method) {
		RequestMapping methodRm = AnnotationUtils.findAnnotation(method, RequestMapping.class);
		if (methodRm == null) {
			return null;
		}
		RequestMapping classRm = AnnotationUtils.findAnnotation(method.getDeclaringClass(), RequestMapping.class);
		String prefix = firstPathSegment(classRm);
		String suffix = firstPathSegment(methodRm);
		String fullPath = combinePaths(prefix, suffix);
		if (fullPath.isEmpty()) {
			return null;
		}
		HttpMethodHint http = mapRequestMethod(methodRm.method());
		return new Resolved(fullPath, http);
	}

	private static String firstPathSegment(RequestMapping rm) {
		if (rm == null) {
			return "";
		}
		String[] p = rm.path();
		if (p.length == 0) {
			p = rm.value();
		}
		if (p.length == 0) {
			return "";
		}
		return p[0];
	}

	private static String combinePaths(String prefix, String suffix) {
		String a = normalizePath(prefix);
		String b = normalizePath(suffix);
		if (a.isEmpty()) {
			return b;
		}
		if (b.isEmpty()) {
			return a;
		}
		String a1 = a.endsWith("/") ? a.substring(0, a.length() - 1) : a;
		String b1 = b.startsWith("/") ? b : "/" + b;
		return a1 + b1;
	}

	private static String normalizePath(String p) {
		if (p == null || p.isBlank()) {
			return "";
		}
		String t = p.trim();
		return t.startsWith("/") ? t : "/" + t;
	}

	private static HttpMethodHint mapRequestMethod(RequestMethod[] methods) {
		if (methods == null || methods.length == 0) {
			return HttpMethodHint.GET;
		}
		return switch (methods[0]) {
			case GET -> HttpMethodHint.GET;
			case POST -> HttpMethodHint.POST;
			case PUT -> HttpMethodHint.PUT;
			case PATCH -> HttpMethodHint.PATCH;
			case DELETE -> HttpMethodHint.DELETE;
			default -> HttpMethodHint.GET;
		};
	}

	public record Resolved(String path, HttpMethodHint httpMethod) {
	}
}
