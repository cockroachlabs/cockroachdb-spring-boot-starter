package com.cockroachlabs.petclinic.appointment;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import com.cockroachlabs.petclinic.clinic.Clinic;
import com.cockroachlabs.petclinic.vet.Vet;

/**
 * A clinic's open slots for one day.
 *
 * @param readAt the historical timestamp the follower read was served at
 * @param readTook wall-clock time the read transaction took
 */
public record Availability(Clinic clinic, LocalDate date, List<Vet> vets, List<LocalTime> times,
		Map<String, Slot> slots, Instant readAt, Duration readTook) {

	public Slot slot(Vet vet, LocalTime time) {
		return slots.get(key(vet, time));
	}

	public long freeCount() {
		return slots.values().stream().filter(Slot::free).count();
	}

	public Duration staleness() {
		return Duration.between(readAt, Instant.now());
	}

	static String key(Vet vet, LocalTime time) {
		return vet.getId() + "@" + time;
	}

}
