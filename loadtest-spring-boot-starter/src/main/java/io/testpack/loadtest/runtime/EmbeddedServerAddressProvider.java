package io.testpack.loadtest.runtime;

import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import jakarta.servlet.ServletContext;

@Component
public class EmbeddedServerAddressProvider {

	private volatile int port = 8080;

	private final ServletContext servletContext;

	public EmbeddedServerAddressProvider(ObjectProvider<ServletContext> servletContext) {
		this.servletContext = servletContext.getIfAvailable();
	}

	@EventListener
	public void onWebServerInitialized(WebServerInitializedEvent event) {
		this.port = event.getWebServer().getPort();
	}

	public int getPort() {
		return port;
	}

	public String contextPath() {
		if (servletContext == null) {
			return "";
		}
		return Optional.ofNullable(servletContext.getContextPath()).orElse("");
	}

	public String localBaseUrl() {
		return "http://127.0.0.1:" + port + contextPath();
	}
}
