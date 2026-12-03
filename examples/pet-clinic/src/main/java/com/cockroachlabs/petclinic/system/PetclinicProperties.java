package com.cockroachlabs.petclinic.system;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Identity of this app instance. One instance runs per region, each connected to SQL
 * gateway nodes in its own region (see the nyc/sfo/lon profiles).
 *
 * @param clinic the clinic this instance serves by default (nyc, sfo, lon)
 * @param region the CockroachDB region this instance runs in
 * @param dbPort SQL port of a gateway node in this instance's region
 */
@ConfigurationProperties("petclinic")
public record PetclinicProperties(String clinic, String region, int dbPort) {
}
