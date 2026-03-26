package io.testpack.loadtest.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Conditional;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

import io.testpack.loadtest.security.LoadTestSecurityFilter;

@AutoConfiguration
@AutoConfigureAfter(LoadTestAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Conditional(LoadTestSecurityEnabledCondition.class)
@EnableConfigurationProperties(LoadTestSecurityProperties.class)
public class LoadTestSecurityAutoConfiguration {

	@Bean
	FilterRegistrationBean<LoadTestSecurityFilter> loadTestSecurityFilterRegistration(
			LoadTestProperties loadTestProperties,
			LoadTestSecurityProperties securityProperties) {
		securityProperties.validate();
		FilterRegistrationBean<LoadTestSecurityFilter> bean = new FilterRegistrationBean<>(
				new LoadTestSecurityFilter(loadTestProperties, securityProperties));
		bean.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
		bean.addUrlPatterns("/*");
		return bean;
	}
}
