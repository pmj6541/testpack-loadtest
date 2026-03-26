package io.testpack.loadtest.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "loadtest")
public class LoadTestProperties {

	private boolean enabled = false;

	private String basePath = "/loadtest";

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getBasePath() {
		return basePath;
	}

	public void setBasePath(String basePath) {
		this.basePath = normalizeBasePath(basePath);
	}

	static String normalizeBasePath(String raw) {
		if (raw == null || raw.isBlank()) {
			return "/loadtest";
		}
		String p = raw.trim();
		if (!p.startsWith("/")) {
			p = "/" + p;
		}
		while (p.length() > 1 && p.endsWith("/")) {
			p = p.substring(0, p.length() - 1);
		}
		return p;
	}
}
