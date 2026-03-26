package io.testpack.loadtest.autoconfigure;

import org.springframework.boot.autoconfigure.condition.AllNestedConditions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.ConfigurationCondition.ConfigurationPhase;

/**
 * {@code loadtest.enabled} 와 {@code loadtest.security.enabled} 가 모두 true일 때만 보안 자동구성을 적용한다.
 * (Spring Boot 3.x 에서는 {@link ConditionalOnProperty} 를 클래스에 반복할 수 없다.)
 */
public class LoadTestSecurityEnabledCondition extends AllNestedConditions {

	public LoadTestSecurityEnabledCondition() {
		super(ConfigurationPhase.REGISTER_BEAN);
	}

	@ConditionalOnProperty(prefix = "loadtest", name = "enabled", havingValue = "true")
	static class OnLoadTestEnabled {
	}

	@ConditionalOnProperty(prefix = "loadtest.security", name = "enabled", havingValue = "true")
	static class OnSecurityEnabled {
	}
}
