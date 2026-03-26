package io.testpack.loadtest.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.testpack.loadtest.model.HttpMethodHint;
import io.testpack.loadtest.model.LatencySummary;
import io.testpack.loadtest.model.LoadTestMode;
import io.testpack.loadtest.model.LoadTestRunRequest;
import io.testpack.loadtest.model.LoadTestRunResult;
import io.testpack.loadtest.registry.LoadTestScenarioRegistry;
import io.testpack.loadtest.registry.RegisteredScenario;
import io.testpack.loadtest.runtime.EmbeddedServerAddressProvider;
import io.testpack.loadtest.util.LoadTestInvocationArgsParser;

@Service
public class LoadTestExecutionService {

	private static final int MAX_SAMPLES = 200_000;
	private static final int MAX_ERROR_SAMPLES = 20;

	private final LoadTestScenarioRegistry registry;
	private final ApplicationContext applicationContext;
	private final EmbeddedServerAddressProvider serverAddress;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(30))
			.build();

	public LoadTestExecutionService(
			LoadTestScenarioRegistry registry,
			ApplicationContext applicationContext,
			EmbeddedServerAddressProvider serverAddress,
			ObjectMapper objectMapper) {
		this.registry = registry;
		this.applicationContext = applicationContext;
		this.serverAddress = serverAddress;
		this.objectMapper = objectMapper;
	}

	public LoadTestRunResult run(LoadTestRunRequest request) throws Exception {
		request.validate();
		RegisteredScenario scenario = registry.find(request.getScenarioId())
				.orElseThrow(() -> new IllegalArgumentException("Unknown scenario: " + request.getScenarioId()));
		if (request.getMode() == LoadTestMode.WHITE) {
			return runWhite(scenario, request);
		}
		assertBlackboxHttpMethodSupported(scenario);
		return runBlack(scenario, request);
	}

	private static void assertBlackboxHttpMethodSupported(RegisteredScenario scenario) {
		if (!scenario.httpMethod().isBlackboxSupported()) {
			throw new IllegalArgumentException(
					"블랙박스 부하는 HTTP " + scenario.httpMethod()
							+ " 을(를) 지원하지 않습니다. (DELETE·PUT은 미지원 — 화이트박스만 사용하세요)");
		}
	}

	private LoadTestRunResult runWhite(RegisteredScenario scenario, LoadTestRunRequest request) throws Exception {
		Object bean = applicationContext.getBean(scenario.beanName());
		final Object[] invokeArgs = LoadTestInvocationArgsParser.parse(objectMapper, scenario.method(),
				scenario.invokeArgsJson());
		int iterations = request.getIterations();
		int concurrency = Math.min(request.getConcurrency(), iterations);
		ExecutorService pool = Executors.newFixedThreadPool(concurrency);
		List<Long> latencies = new ArrayList<>(Math.min(iterations, 10_000));
		AtomicLong success = new AtomicLong();
		AtomicLong failure = new AtomicLong();
		Deque<String> errors = new ConcurrentLinkedDeque<>();
		AtomicLong next = new AtomicLong();
		Instant started = Instant.now();

		try {
			List<Future<?>> futures = new ArrayList<>(concurrency);
			for (int i = 0; i < concurrency; i++) {
				futures.add(pool.submit(() -> {
					while (true) {
						long n = next.getAndIncrement();
						if (n >= iterations) {
							break;
						}
						long t0 = System.nanoTime();
						try {
							scenario.method().setAccessible(true);
							scenario.method().invoke(bean, invokeArgs);
							success.incrementAndGet();
							recordLatency(latencies, t0);
						}
						catch (Exception ex) {
							failure.incrementAndGet();
							recordLatency(latencies, t0);
							pushError(errors, ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
						}
					}
				}));
			}
			for (Future<?> f : futures) {
				f.get();
			}
		}
		finally {
			pool.shutdownNow();
		}

		Instant finished = Instant.now();
		return buildResult(scenario.id(), LoadTestMode.WHITE, iterations, success.get(), failure.get(), latencies,
				new ArrayList<>(errors), started, finished);
	}

	private LoadTestRunResult runBlack(RegisteredScenario scenario, LoadTestRunRequest request) throws Exception {
		URI uri = resolveUri(scenario);
		int iterations = request.getIterations();
		int concurrency = Math.min(request.getConcurrency(), iterations);
		ExecutorService pool = Executors.newFixedThreadPool(concurrency);
		List<Long> latencies = new ArrayList<>(Math.min(iterations, 10_000));
		AtomicLong success = new AtomicLong();
		AtomicLong failure = new AtomicLong();
		Deque<String> errors = new ConcurrentLinkedDeque<>();
		AtomicLong next = new AtomicLong();
		Instant started = Instant.now();

		try {
			List<Future<?>> futures = new ArrayList<>(concurrency);
			for (int i = 0; i < concurrency; i++) {
				futures.add(pool.submit(() -> {
					while (true) {
						long n = next.getAndIncrement();
						if (n >= iterations) {
							break;
						}
						long t0 = System.nanoTime();
						try {
							HttpRequest httpReq = buildBlackHttpRequest(scenario, uri, request.getTimeoutMillis());
							HttpResponse<Void> resp = httpClient.send(httpReq,
									HttpResponse.BodyHandlers.discarding());
							int code = resp.statusCode();
							if (code >= 200 && code < 400) {
								success.incrementAndGet();
							}
							else {
								failure.incrementAndGet();
								pushError(errors, "HTTP " + code);
							}
							recordLatency(latencies, t0);
						}
						catch (Exception ex) {
							failure.incrementAndGet();
							recordLatency(latencies, t0);
							pushError(errors, ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
						}
					}
				}));
			}
			for (Future<?> f : futures) {
				f.get();
			}
		}
		finally {
			pool.shutdownNow();
		}

		Instant finished = Instant.now();
		return buildResult(scenario.id(), LoadTestMode.BLACK, iterations, success.get(), failure.get(), latencies,
				new ArrayList<>(errors), started, finished);
	}

	private static HttpRequest buildBlackHttpRequest(RegisteredScenario scenario, URI uri, long timeoutMillis) {
		HttpMethodHint method = scenario.httpMethod();
		if (!method.isBlackboxSupported()) {
			throw new IllegalStateException("블랙박스에서 지원하지 않는 HTTP 메서드: " + method);
		}
		String bodyJson = scenario.bodyJson() == null ? "" : scenario.bodyJson();
		boolean hasBody = !bodyJson.isBlank();
		HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(Math.max(1, timeoutMillis)));
		if (hasBody && method == HttpMethodHint.GET) {
			throw new IllegalArgumentException(
					"GET 블랙박스는 요청 본문을 지원하지 않습니다. path에 ?query= 형태로 넣거나 POST를 사용하세요.");
		}
		if (hasBody) {
			String ct = scenario.bodyContentType();
			b.header("Content-Type", ct == null || ct.isBlank() ? "application/json" : ct.trim());
			HttpRequest.BodyPublisher pub = HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8);
			return switch (method) {
				case POST -> b.POST(pub).build();
				case PATCH -> b.method("PATCH", pub).build();
				case GET, PUT, DELETE -> throw new IllegalStateException();
			};
		}
		return switch (method) {
			case GET -> b.GET().build();
			case POST -> b.POST(HttpRequest.BodyPublishers.noBody()).build();
			case PATCH -> b.method("PATCH", HttpRequest.BodyPublishers.noBody()).build();
			case PUT, DELETE -> throw new IllegalStateException();
		};
	}

	private URI resolveUri(RegisteredScenario scenario) {
		if (scenario.absoluteUrl() != null && !scenario.absoluteUrl().isBlank()) {
			return URI.create(scenario.absoluteUrl().trim());
		}
		if (scenario.path() == null || scenario.path().isBlank()) {
			throw new IllegalArgumentException("Blackbox mode requires path or absoluteUrl on @LoadTestable");
		}
		String path = scenario.path().trim();
		if (!path.startsWith("/")) {
			path = "/" + path;
		}
		return URI.create(serverAddress.localBaseUrl() + path);
	}

	private static void pushError(Deque<String> errors, String msg) {
		if (errors.size() >= MAX_ERROR_SAMPLES) {
			errors.pollFirst();
		}
		errors.addLast(msg);
	}

	private static void recordLatency(List<Long> latencies, long startNanos) {
		long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
		synchronized (latencies) {
			if (latencies.size() < MAX_SAMPLES) {
				latencies.add(ms);
			}
		}
	}

	private static LoadTestRunResult buildResult(
			String scenarioId,
			LoadTestMode mode,
			long plannedIterations,
			long success,
			long failure,
			List<Long> latencies,
			List<String> sampleErrors,
			Instant started,
			Instant finished) {
		long total = success + failure;
		double seconds = Math.max(0.001, (finished.toEpochMilli() - started.toEpochMilli()) / 1000.0);
		double rps = total / seconds;
		double errorRate = total == 0 ? 0.0 : (failure * 100.0) / total;
		LatencySummary latency = summarize(latencies);
		return new LoadTestRunResult(
				scenarioId,
				mode,
				total,
				success,
				failure,
				rps,
				errorRate,
				latency,
				sampleErrors,
				started,
				finished);
	}

	private static LatencySummary summarize(List<Long> millis) {
		if (millis.isEmpty()) {
			return new LatencySummary(0, 0, 0, 0, 0, 0);
		}
		long[] arr;
		synchronized (millis) {
			arr = millis.stream().mapToLong(Long::longValue).toArray();
		}
		Arrays.sort(arr);
		int n = arr.length;
		long min = arr[0];
		long max = arr[n - 1];
		double mean = Arrays.stream(arr).average().orElse(0);
		return new LatencySummary(min, max, mean, percentile(arr, 0.50), percentile(arr, 0.95),
				percentile(arr, 0.99));
	}

	private static long percentile(long[] sorted, double p) {
		if (sorted.length == 0) {
			return 0;
		}
		int idx = (int) Math.ceil(p * sorted.length) - 1;
		if (idx < 0) {
			idx = 0;
		}
		if (idx >= sorted.length) {
			idx = sorted.length - 1;
		}
		return sorted[idx];
	}
}
