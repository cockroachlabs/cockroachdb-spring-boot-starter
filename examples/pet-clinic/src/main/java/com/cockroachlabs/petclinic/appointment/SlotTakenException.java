package com.cockroachlabs.petclinic.appointment;

/** The slot was booked by someone else after the (stale) availability read. */
public class SlotTakenException extends RuntimeException {

	SlotTakenException(String message) {
		super(message);
	}

}
