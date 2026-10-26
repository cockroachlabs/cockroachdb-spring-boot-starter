package com.cockroachlabs.petclinic.appointment;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.cockroachlabs.data.test.CockroachDBConcurrencyRunner;
import com.cockroachlabs.petclinic.EnabledIfClusterRunning;
import com.cockroachlabs.petclinic.clinic.Clinic;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs against the local cluster as the London instance (europe-west1), booking at the
 * San Francisco clinic (us-west1) -- the cross-region case.
 */
@SpringBootTest(properties = "spring.profiles.active=lon")
@EnabledIfClusterRunning
class AppointmentIntegrationTests {

	static final UUID DR_ORTEGA = UUID.fromString("a0000000-0000-4000-8000-000000000004");

	static final UUID JEAN_COLEMAN = UUID.fromString("b0000000-0000-4000-8000-000000000006");

	static final UUID MAX = UUID.fromString("c0000000-0000-4000-8000-000000000008");

	@Autowired
	AvailabilityService availabilityService;

	@Autowired
	BookingService bookingService;

	@Autowired
	ClinicRepository clinics;

	@Test
	void availabilityIsAFollowerRead() {
		Clinic sfo = clinics.getByCode("sfo");

		Availability availability = availabilityService.availability(sfo.getId(), freshDay(sfo));

		// follower_read_timestamp() is roughly 4.8s behind the present.
		assertThat(availability.staleness()).isGreaterThan(Duration.ofSeconds(3));
		assertThat(availability.vets()).hasSize(2);
		assertThat(availability.freeCount()).isEqualTo(2L * availability.times().size());
	}

	@Test
	void racingReceptionistsBookASlotExactlyOnce() {
		Clinic sfo = clinics.getByCode("sfo");
		Instant slot = freshDay(sfo).atTime(LocalTime.of(10, 0)).atZone(sfo.getZoneId()).toInstant();

		CockroachDBConcurrencyRunner.Result result = CockroachDBConcurrencyRunner.run(8, 1,
				() -> bookingService.book(sfo.getId(), DR_ORTEGA, JEAN_COLEMAN, MAX, slot, "Race", "test"));

		assertThat(result.successes()).isEqualTo(1);
		assertThat(result.errors()).hasSize(7).allMatch(SlotTakenException.class::isInstance);
	}

	@Test
	void bookedSlotDisappearsFromAvailabilityOnceTheFollowerReadCatchesUp() throws InterruptedException {
		Clinic sfo = clinics.getByCode("sfo");
		LocalDate day = freshDay(sfo);
		Instant slot = day.atTime(LocalTime.of(11, 30)).atZone(sfo.getZoneId()).toInstant();

		bookingService.book(sfo.getId(), DR_ORTEGA, JEAN_COLEMAN, MAX, slot, "Follow-up", "test");

		// Immediately afterwards the follower read may still show the slot free...
		Thread.sleep(Duration.ofSeconds(6).toMillis());
		// ...but after the follower-read window it must be taken.
		Availability availability = availabilityService.availability(sfo.getId(), day);
		assertThat(availability.freeCount()).isEqualTo(2L * availability.times().size() - 1);
	}

	/** A random future day nobody else is booking on, so reruns don't collide. */
	private static LocalDate freshDay(Clinic clinic) {
		return LocalDate.now(clinic.getZoneId()).plusYears(5).plusDays(ThreadLocalRandom.current().nextInt(0, 20_000));
	}

}
