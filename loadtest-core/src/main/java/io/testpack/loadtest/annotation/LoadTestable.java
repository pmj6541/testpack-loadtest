package io.testpack.loadtest.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.testpack.loadtest.model.HttpMethodHint;

@Documented
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface LoadTestable {

	String id() default "";

	String name() default "";

	/**
	 * 블랙박스 HTTP 메서드. 비어 있지 않으면 그대로 사용한다.
	 * {@link #path()} 가 비어 있고 Spring MVC 매핑(@PostMapping 등)에서 추론되면 그 결과가 우선한다.
	 * 블랙박스 부하는 {@link io.testpack.loadtest.model.HttpMethodHint#isBlackboxSupported()} 가 true 인 메서드만 가능 (DELETE·PUT 제외).
	 */
	HttpMethodHint httpMethod() default HttpMethodHint.GET;

	/**
	 * 블랙박스 상대 경로. 비어 있으면 동일 메서드의 Spring MVC 매핑(@GetMapping, @PostMapping, @RequestMapping 등)과
	 * 클래스 수준 {@code @RequestMapping} 접두를 합쳐 자동 추론한다.
	 */
	String path() default "";

	String absoluteUrl() default "";

	/**
	 * 화이트박스 호출 시 메서드 인자를 JSON 배열 문자열로 지정한다. 비어 있으면 무인자 메서드만 등록된다.
	 */
	String invokeArgsJson() default "";

	/**
	 * 블랙박스 HTTP 요청 본문(UTF-8). 비어 있으면 본문 없음. POST/PUT/PATCH에 주로 사용한다.
	 * GET은 본문을 붙이지 않는다(쿼리는 {@link #path}에 {@code ?a=1} 형태로 넣는다).
	 */
	String bodyJson() default "";

	/**
	 * {@link #bodyJson} 이 있을 때 Content-Type. 기본 application/json.
	 */
	String bodyContentType() default "application/json";
}
