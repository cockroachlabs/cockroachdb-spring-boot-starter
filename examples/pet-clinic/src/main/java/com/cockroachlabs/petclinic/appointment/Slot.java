package com.cockroachlabs.petclinic.appointment;

import java.time.Instant;
import java.time.ZonedDateTime;

import com.cockroachlabs.petclinic.vet.Vet;

/** One bookable half hour with one vet, as seen by a follower read. */
public record Slot(Vet vet, ZonedDateTime localStart, boolean free) {

	public Instant startsAt() {
		return localStart.toInstant();
	}

}
