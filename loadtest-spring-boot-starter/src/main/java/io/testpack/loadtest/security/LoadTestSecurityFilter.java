package io.testpack.loadtest.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import io.testpack.loadtest.autoconfigure.LoadTestProperties;
import io.testpack.loadtest.autoconfigure.LoadTestSecurityMode;
import io.testpack.loadtest.autoconfigure.LoadTestSecurityProperties;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class LoadTestSecurityFilter extends OncePerRequestFilter {

	private static final String REALM = "LoadTest";

	private final LoadTestProperties loadTestProperties;
	private final LoadTestSecurityProperties securityProperties;

	public LoadTestSecurityFilter(LoadTestProperties loadTestProperties, LoadTestSecurityProperties securityProperties) {
		this.loadTestProperties = loadTestProperties;
		this.securityProperties = securityProperties;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		if (!matchesLoadTestPath(request)) {
			filterChain.doFilter(request, response);
			return;
		}

		if (securityProperties.getMode() == LoadTestSecurityMode.BASIC) {
			if (authorizedBasic(request)) {
				filterChain.doFilter(request, response);
				return;
			}
			response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"" + REALM + "\"");
			response.sendError(HttpStatus.UNAUTHORIZED.value(), "관리자 인증이 필요합니다.");
			return;
		}

		if (authorizedToken(request)) {
			filterChain.doFilter(request, response);
			return;
		}
		response.sendError(HttpStatus.UNAUTHORIZED.value(), "유효한 토큰이 필요합니다.");
	}

	private boolean matchesLoadTestPath(HttpServletRequest request) {
		String base = loadTestProperties.getBasePath();
		String prefix = request.getContextPath() + base;
		String uri = request.getRequestURI();
		return uri.equals(prefix) || uri.startsWith(prefix + "/");
	}

	private boolean authorizedBasic(HttpServletRequest request) {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.regionMatches(true, 0, "Basic ", 0, 6)) {
			return false;
		}
		try {
			String decoded = new String(Base64.getDecoder().decode(header.substring(6).trim()), StandardCharsets.UTF_8);
			int colon = decoded.indexOf(':');
			if (colon < 0) {
				return false;
			}
			String user = decoded.substring(0, colon);
			String pass = decoded.substring(colon + 1);
			return timingSafeEquals(user, securityProperties.getUsername())
					&& timingSafeEquals(pass, securityProperties.getPassword());
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}

	private boolean authorizedToken(HttpServletRequest request) {
		String configured = securityProperties.getToken();
		String bearer = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (bearer != null && bearer.regionMatches(true, 0, "Bearer ", 0, 7)) {
			return timingSafeEquals(bearer.substring(7).trim(), configured);
		}
		String headerToken = request.getHeader("X-LoadTest-Token");
		if (headerToken != null) {
			return timingSafeEquals(headerToken, configured);
		}
		return false;
	}

	private static boolean timingSafeEquals(String a, String b) {
		if (a == null || b == null) {
			return false;
		}
		byte[] x = a.getBytes(StandardCharsets.UTF_8);
		byte[] y = b.getBytes(StandardCharsets.UTF_8);
		if (x.length != y.length) {
			return false;
		}
		return MessageDigest.isEqual(x, y);
	}
}
