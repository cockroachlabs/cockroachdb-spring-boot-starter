package com.cockroachlabs.petclinic.appointment;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.cockroachlabs.data.annotation.FollowerRead;
import com.cockroachlabs.petclinic.clinic.Clinic;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;
import com.cockroachlabs.petclinic.vet.Vet;
import com.cockroachlabs.petclinic.vet.VetRepository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Checking available hours is a <em>follower read</em>.
 * <p>
 * {@code @FollowerRead} runs the method in a read-only transaction
 * {@code AS OF SYSTEM TIME follower_read_timestamp()} (about 4.8s in the past). Every
 * region holds a replica of every clinic's appointments, so the nearest replica answers
 * -- browsing San Francisco's calendar from London never crosses the Atlantic. The slight
 * staleness is harmless: booking re-checks the slot against the leaseholder (see
 * {@link BookingService}).
 */
@Service
public class AvailabilityService {

	private final ClinicRepository clinics;

	private final VetRepository vets;

	private final AppointmentRepository appointments;

	private final JdbcClient jdbc;

	AvailabilityService(ClinicRepository clinics, VetRepository vets, AppointmentRepository appointments,
			JdbcClient jdbc) {
		this.clinics = clinics;
		this.vets = vets;
		this.appointments = appointments;
		this.jdbc = jdbc;
	}

	@FollowerRead(staleParam = "")
	public Availability availability(UUID clinicId, LocalDate date) {
		long start = System.nanoTime();
		Clinic clinic = clinics.getClinic(clinicId);

		ZonedDateTime dayStart = date.atStartOfDay(clinic.getZoneId());
		List<Vet> clinicVets = vets.findAtClinic(clinic.getRegion(), clinicId);
		Set<String> booked = new HashSet<>();
		for (Appointment a : appointments.findBooked(clinic.getRegion(), clinicId, dayStart.toInstant(),
				dayStart.plusDays(1).toInstant())) {
			booked.add(Availability.key(a.getVet(), a.getStartsAt().atZone(clinic.getZoneId()).toLocalTime()));
		}

		// Inside an AS OF SYSTEM TIME transaction this is the historical read timestamp.
		Instant readAt = jdbc.sql("SELECT transaction_timestamp()").query(Instant.class).single();

		List<LocalTime> times = new ArrayList<>();
		for (LocalTime t = clinic.getOpensAt(); t
			.isBefore(clinic.getClosesAt()); t = t.plusMinutes(clinic.getSlotMinutes())) {
			times.add(t);
		}

		Instant now = Instant.now();
		Map<String, Slot> slots = new LinkedHashMap<>();
		for (Vet vet : clinicVets) {
			for (LocalTime time : times) {
				ZonedDateTime localStart = date.atTime(time).atZone(clinic.getZoneId());
				String key = Availability.key(vet, time);
				boolean free = !booked.contains(key) && localStart.toInstant().isAfter(now);
				slots.put(key, new Slot(vet, localStart, free));
			}
		}

		return new Availability(clinic, date, clinicVets, times, slots, readAt,
				Duration.ofNanos(System.nanoTime() - start));
	}

}
