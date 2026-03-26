package io.testpack.demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.testpack.loadtest.annotation.LoadTestable;

@RestController
public class DemoPingController {

	@LoadTestable(name = "ping")
	@GetMapping("/api/ping")
	public String ping() {
		return "pong";
	}
}
