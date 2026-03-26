package io.testpack.loadtest.model;

public record LatencySummary(
		long minMillis,
		long maxMillis,
		double meanMillis,
		long p50Millis,
		long p95Millis,
		long p99Millis
) {
}
