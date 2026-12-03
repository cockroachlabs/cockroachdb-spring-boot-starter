package com.cockroachlabs.petclinic.appointment;

import java.time.Duration;

/**
 * Proof of where a booking was decided.
 *
 * @param leaseholderLocality locality of the leaseholder of the range holding the new row
 * @param gatewayRegion region of the SQL gateway node this app talks to
 * @param took wall-clock time of the booking transaction, retries included
 */
public record BookingReceipt(Appointment appointment, String petName, String leaseholderLocality, String gatewayRegion,
		Duration took) {
}
