package io.testpack.loadtest.registry;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class LoadTestScenarioRegistry {

	private final Map<String, RegisteredScenario> byId = new ConcurrentHashMap<>();

	public void register(RegisteredScenario scenario) {
		byId.put(scenario.id(), scenario);
	}

	public Optional<RegisteredScenario> find(String id) {
		return Optional.ofNullable(byId.get(id));
	}

	public Collection<RegisteredScenario> all() {
		return byId.values();
	}

	public void clear() {
		byId.clear();
	}
}
