package io.testpack.loadtest.model;

import java.time.Instant;
import java.util.List;

public record LoadTestRunResult(
		String scenarioId,
		LoadTestMode mode,
		long totalRequests,
		long successCount,
		long failureCount,
		double throughputRps,
		double errorRate,
		LatencySummary latency,
		List<String> sampleErrors,
		Instant startedAt,
		Instant finishedAt
) {
}
