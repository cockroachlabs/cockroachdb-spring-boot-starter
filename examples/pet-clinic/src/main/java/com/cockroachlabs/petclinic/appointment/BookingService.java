package com.cockroachlabs.petclinic.appointment;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.UUID;

import com.cockroachlabs.data.annotation.CockroachDBTransactional;
import com.cockroachlabs.petclinic.clinic.Clinic;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;
import com.cockroachlabs.petclinic.owner.OwnerRepository;
import com.cockroachlabs.petclinic.owner.Pet;
import com.cockroachlabs.petclinic.vet.Vet;
import com.cockroachlabs.petclinic.vet.VetRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Booking an appointment MUST talk to the leaseholder.
 * <p>
 * The availability page may be ~5 seconds stale, so booking never trusts it.
 * {@code @CockroachDBTransactional} opens a SERIALIZABLE read-write transaction -- no
 * {@code AS OF SYSTEM TIME} -- so the slot check and the insert are served by the
 * leaseholder of the slot's range, in the clinic's home region. Two receptionists racing
 * for the same slot from different continents get exactly one booking: the loser either
 * sees the row, hits the unique index, or gets a 40001 that the starter retries until it
 * sees the row.
 */
@Service
public class BookingService {

	private final ClinicRepository clinics;

	private final VetRepository vets;

	private final OwnerRepository owners;

	private final AppointmentRepository appointments;

	BookingService(ClinicRepository clinics, VetRepository vets, OwnerRepository owners,
			AppointmentRepository appointments) {
		this.clinics = clinics;
		this.vets = vets;
		this.owners = owners;
		this.appointments = appointments;
	}

	@CockroachDBTransactional
	public Appointment book(UUID clinicId, UUID vetId, UUID ownerId, UUID petId, Instant startsAt, String description,
			String bookedBy) {
		Clinic clinic = clinics.getClinic(clinicId);
		Vet vet = vets.findById(vetId)
			.filter(v -> v.getClinicId().equals(clinicId))
			.orElseThrow(() -> new IllegalArgumentException("Vet " + vetId + " does not work at " + clinic.getName()));
		Pet pet = owners.getOwner(ownerId).getPet(petId);
		validateSlot(clinic, startsAt);

		if (!appointments.lockSlot(clinic.getRegion(), vetId, startsAt).isEmpty()) {
			throw new SlotTakenException(slotTaken(vet, clinic, startsAt));
		}
		try {
			return appointments.saveAndFlush(
					new Appointment(clinicId, clinic.getRegion(), vet, pet.getId(), startsAt, description, bookedBy));
		}
		catch (DataIntegrityViolationException ex) {
			// one_booking_per_vet_slot: a concurrent booking committed first.
			throw new SlotTakenException(slotTaken(vet, clinic, startsAt));
		}
	}

	private void validateSlot(Clinic clinic, Instant startsAt) {
		ZonedDateTime local = startsAt.atZone(clinic.getZoneId());
		LocalTime time = local.toLocalTime();
		boolean onBoundary = time.getSecond() == 0 && time.getNano() == 0
				&& (time.getHour() * 60 + time.getMinute()) % clinic.getSlotMinutes() == 0;
		if (!onBoundary || time.isBefore(clinic.getOpensAt()) || !time.isBefore(clinic.getClosesAt())) {
			throw new IllegalArgumentException("Not a bookable slot at " + clinic.getName() + ": " + local);
		}
		if (!startsAt.isAfter(Instant.now())) {
			throw new IllegalArgumentException("That slot is in the past");
		}
	}

	private static String slotTaken(Vet vet, Clinic clinic, Instant startsAt) {
		return "Sorry, Dr. " + vet.getLastName() + " was just booked at "
				+ startsAt.atZone(clinic.getZoneId()).toLocalTime() + " by someone else. "
				+ "The availability you saw was a follower read a few seconds old; "
				+ "the leaseholder had the final word.";
	}

}
