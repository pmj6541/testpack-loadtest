package io.testpack.loadtest.autoconfigure;

import java.net.URI;
import java.util.List;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.testpack.loadtest.model.LoadTestRunRequest;
import io.testpack.loadtest.model.LoadTestRunResult;
import io.testpack.loadtest.model.ScenarioSummary;
import io.testpack.loadtest.registry.LoadTestScenarioRegistry;
import io.testpack.loadtest.registry.RegisteredScenario;
import io.testpack.loadtest.service.LoadTestExecutionService;

@AutoConfiguration
@AutoConfigureAfter(JacksonAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "loadtest", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(LoadTestProperties.class)
@ComponentScan(basePackages = {
		"io.testpack.loadtest.registry",
		"io.testpack.loadtest.scanner",
		"io.testpack.loadtest.runtime",
		"io.testpack.loadtest.service"
})
public class LoadTestAutoConfiguration {

	@org.springframework.context.annotation.Bean
	RouterFunction<ServerResponse> loadTestRouterFunction(
			LoadTestProperties props,
			ObjectMapper objectMapper,
			LoadTestScenarioRegistry registry,
			LoadTestExecutionService executionService) {
		String b = props.getBasePath();
		return RouterFunctions.route()
				.GET(b, request -> ServerResponse.temporaryRedirect(URI.create(b + "/")).build())
				// 일부 브라우저/환경에서 favicon 리다이렉트가 무시될 수 있어 PNG를 직접 내려준다.
				.GET("/favicon.ico", request -> testPackLogoPng())
				.GET(b + "/favicon.ico", request -> testPackLogoPng())
				.GET(b + "/testpack-logo.png", request -> testPackLogoPng())
				.GET(b + "/", request -> indexHtml())
				.GET(b + "/api/scenarios", request -> listScenarios(registry, request))
				.POST(b + "/api/run", request -> runLoad(request, objectMapper, executionService))
				.build();
	}

	private static ServerResponse indexHtml() {
		Resource html = new ClassPathResource("META-INF/loadtest-ui/index.html");
		return ServerResponse.ok().contentType(MediaType.TEXT_HTML).body(html);
	}

	private static ServerResponse testPackLogoPng() {
		Resource png = new ClassPathResource("META-INF/loadtest-ui/testpack-logo.png");
		return ServerResponse.ok().contentType(MediaType.IMAGE_PNG).body(png);
	}

	private static ServerResponse listScenarios(LoadTestScenarioRegistry registry, ServerRequest request) {
		String forMode = request.param("forMode").orElse("ALL").trim().toUpperCase();
		List<ScenarioSummary> list = registry.all().stream()
				.map(LoadTestAutoConfiguration::toSummary)
				.filter(summary -> switch (forMode) {
					case "WHITE" -> summary.serviceLayer();
					case "BLACK" -> summary.httpCapable();
					default -> true;
				})
				.toList();
		return ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).body(list);
	}

	private static ScenarioSummary toSummary(RegisteredScenario s) {
		String path = s.path() == null ? "" : s.path();
		String absoluteUrl = s.absoluteUrl() == null ? "" : s.absoluteUrl();
		boolean hasUrl = !path.isBlank() || !absoluteUrl.isBlank();
		boolean httpCapable = hasUrl && s.httpMethod().isBlackboxSupported();
		return new ScenarioSummary(
				s.id(),
				s.name(),
				s.method().getDeclaringClass().getName(),
				s.method().getName(),
				s.required(),
				s.httpMethod(),
				path,
				absoluteUrl,
				s.serviceLayer(),
				httpCapable);
	}

	private static ServerResponse runLoad(
			ServerRequest request,
			ObjectMapper objectMapper,
			LoadTestExecutionService executionService) {
		try {
			LoadTestRunRequest body = objectMapper.readValue(request.servletRequest().getInputStream(),
					LoadTestRunRequest.class);
			body.validate();
			LoadTestRunResult result = executionService.run(body);
			return ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).body(result);
		}
		catch (IllegalArgumentException ex) {
			return ServerResponse.badRequest().contentType(MediaType.TEXT_PLAIN).body(ex.getMessage());
		}
		catch (Exception ex) {
			String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
			return ServerResponse.status(500).contentType(MediaType.TEXT_PLAIN).body(msg);
		}
	}
}
