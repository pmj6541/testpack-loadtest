package io.testpack.loadtest.scanner;

import java.lang.reflect.Method;

import org.springframework.aop.support.AopUtils;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;

import io.testpack.loadtest.annotation.LoadTestRequired;
import io.testpack.loadtest.annotation.LoadTestable;
import io.testpack.loadtest.model.HttpMethodHint;
import io.testpack.loadtest.mvc.MvcMappingMetadataResolver;
import io.testpack.loadtest.registry.LoadTestScenarioRegistry;
import io.testpack.loadtest.registry.RegisteredScenario;

@Component
public class LoadTestScenarioRegistrar {

	private final ApplicationContext applicationContext;
	private final LoadTestScenarioRegistry registry;

	public LoadTestScenarioRegistrar(ApplicationContext applicationContext, LoadTestScenarioRegistry registry) {
		this.applicationContext = applicationContext;
		this.registry = registry;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void onReady() {
		registry.clear();
		for (String beanName : applicationContext.getBeanDefinitionNames()) {
			Object bean;
			try {
				bean = applicationContext.getBean(beanName);
			}
			catch (Exception ex) {
				continue;
			}
			Class<?> target = AopUtils.getTargetClass(bean);
			ReflectionUtils.doWithMethods(target, method -> registerMethod(beanName, bean, target, method),
					this::isCandidateMethod);
		}
	}

	private boolean isCandidateMethod(Method method) {
		return AnnotationUtils.getAnnotation(method, LoadTestable.class) != null;
	}

	private void registerMethod(String beanName, Object bean, Class<?> targetClass, Method method) {
		LoadTestable loadTestable = AnnotationUtils.findAnnotation(method, LoadTestable.class);
		if (loadTestable == null) {
			return;
		}
		String invokeArgsJson = loadTestable.invokeArgsJson() == null ? "" : loadTestable.invokeArgsJson().trim();
		String bodyJson = loadTestable.bodyJson() == null ? "" : loadTestable.bodyJson();
		String bodyContentType = loadTestable.bodyContentType() == null || loadTestable.bodyContentType().isBlank()
				? "application/json"
				: loadTestable.bodyContentType().trim();
		if (method.getParameterCount() != 0) {
			if (invokeArgsJson.isEmpty()) {
				return;
			}
		}
		else if (!invokeArgsJson.isEmpty()) {
			return;
		}
		Method invokable = ClassUtils.getMostSpecificMethod(method, bean.getClass());
		if (invokable == null) {
			return;
		}
		boolean required = AnnotationUtils.findAnnotation(method, LoadTestRequired.class) != null
				|| AnnotationUtils.findAnnotation(targetClass, LoadTestRequired.class) != null;
		boolean serviceLayer = AnnotationUtils.findAnnotation(targetClass, Service.class) != null;
		String id = loadTestable.id().isBlank()
				? targetClass.getSimpleName() + "." + method.getName()
				: loadTestable.id();
		String name = loadTestable.name().isBlank() ? id : loadTestable.name();

		String path = blank(loadTestable.path());
		String absoluteUrl = blank(loadTestable.absoluteUrl());
		HttpMethodHint httpMethod = loadTestable.httpMethod();

		if (absoluteUrl.isEmpty() && path.isEmpty()) {
			MvcMappingMetadataResolver.Resolved mvc = MvcMappingMetadataResolver.resolve(invokable);
			if (mvc != null) {
				path = mvc.path();
				httpMethod = mvc.httpMethod();
			}
		}

		boolean hasUrl = !path.isBlank() || !absoluteUrl.isBlank();
		boolean httpCapable = hasUrl && httpMethod.isBlackboxSupported();
		if (!serviceLayer && !httpCapable) {
			return;
		}

		registry.register(new RegisteredScenario(
				id,
				name,
				beanName,
				invokable,
				required,
				httpMethod,
				path,
				absoluteUrl,
				serviceLayer,
				invokeArgsJson,
				bodyJson,
				bodyContentType));
	}

	private static String blank(String s) {
		if (s == null || s.isBlank()) {
			return "";
		}
		return s.trim();
	}
}
