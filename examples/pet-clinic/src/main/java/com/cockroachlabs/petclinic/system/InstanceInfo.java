package com.cockroachlabs.petclinic.system;

import java.util.concurrent.atomic.AtomicReference;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Where this app instance is running, and which CockroachDB region its SQL gateway node
 * is in. Shown on every page so the demo audience always knows which "side of the planet"
 * a request came from.
 */
@Component
public class InstanceInfo {

	private final PetclinicProperties properties;

	private final JdbcClient jdbc;

	private final AtomicReference<String> gatewayRegion = new AtomicReference<>();

	InstanceInfo(PetclinicProperties properties, JdbcClient jdbc) {
		this.properties = properties;
		this.jdbc = jdbc;
	}

	public String clinic() {
		return properties.clinic();
	}

	public String region() {
		return properties.region();
	}

	/** Every pooled connection targets the same node, so this is cached once. */
	public String gatewayRegion() {
		return gatewayRegion.updateAndGet(current -> current != null ? current
				: jdbc.sql("SELECT gateway_region()").query(String.class).single());
	}

}
