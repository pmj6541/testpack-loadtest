package io.testpack.loadtest.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "loadtest.security")
public class LoadTestSecurityProperties {

	private boolean enabled = false;

	private LoadTestSecurityMode mode = LoadTestSecurityMode.BASIC;

	private String username = "admin";

	private String password;

	private String token;

	public void validate() {
		if (!enabled) {
			return;
		}
		if (mode == LoadTestSecurityMode.BASIC) {
			if (password == null || password.isBlank()) {
				throw new IllegalStateException(
						"loadtest.security.enabled=true 이고 mode=BASIC 일 때 loadtest.security.password 를 설정해야 합니다.");
			}
		}
		else if (mode == LoadTestSecurityMode.TOKEN) {
			if (token == null || token.isBlank()) {
				throw new IllegalStateException(
						"loadtest.security.enabled=true 이고 mode=TOKEN 일 때 loadtest.security.token 을 설정해야 합니다.");
			}
		}
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public LoadTestSecurityMode getMode() {
		return mode;
	}

	public void setMode(LoadTestSecurityMode mode) {
		this.mode = mode;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public String getToken() {
		return token;
	}

	public void setToken(String token) {
		this.token = token;
	}
}
