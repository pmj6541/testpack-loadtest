package io.testpack.demo;

import org.springframework.stereotype.Service;

import io.testpack.loadtest.annotation.LoadTestable;

@Service
public class DemoBusinessService {

	@LoadTestable(name = "비즈니스 샘플", id = "demo.business.sample")
	public String runSampleWork() {
		return "done";
	}

	@LoadTestable(name = "인자 1개 (JSON)", id = "demo.business.withArg", invokeArgsJson = "[\"hello\"]")
	public String runWithLabel(String label) {
		return "echo:" + label;
	}
}
