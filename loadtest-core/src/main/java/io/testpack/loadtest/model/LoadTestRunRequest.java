package io.testpack.loadtest.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

public final class LoadTestRunRequest {

	@JsonProperty("scenarioId")
	@JsonAlias({ "scenario_id" })
	private String scenarioId;
	private LoadTestMode mode = LoadTestMode.WHITE;
	private int iterations = 100;
	private int concurrency = 4;
	private long timeoutMillis = 30_000L;

	public String getScenarioId() {
		return scenarioId;
	}

	public void setScenarioId(String scenarioId) {
		this.scenarioId = scenarioId;
	}

	public LoadTestMode getMode() {
		return mode;
	}

	public void setMode(LoadTestMode mode) {
		this.mode = mode;
	}

	public int getIterations() {
		return iterations;
	}

	public void setIterations(int iterations) {
		this.iterations = iterations;
	}

	public int getConcurrency() {
		return concurrency;
	}

	public void setConcurrency(int concurrency) {
		this.concurrency = concurrency;
	}

	public long getTimeoutMillis() {
		return timeoutMillis;
	}

	public void setTimeoutMillis(long timeoutMillis) {
		this.timeoutMillis = timeoutMillis;
	}

	public void validate() {
		if (scenarioId == null || scenarioId.isBlank()) {
			throw new IllegalArgumentException(
					"scenarioId is required: 시나리오를 선택했는지 확인하세요. 목록이 비어 있으면 @LoadTestable 이 붙은 메서드가 없거나(화이트박스는 @Service 필요), 모드에 맞는 시나리오가 없는 것입니다.");
		}
		if (mode == null) {
			throw new IllegalArgumentException("mode is required");
		}
		if (iterations < 1) {
			throw new IllegalArgumentException("iterations must be >= 1");
		}
		if (concurrency < 1) {
			throw new IllegalArgumentException("concurrency must be >= 1");
		}
		if (timeoutMillis < 1) {
			throw new IllegalArgumentException("timeoutMillis must be >= 1");
		}
	}
}
