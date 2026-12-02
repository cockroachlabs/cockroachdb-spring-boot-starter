package com.cockroachlabs.petclinic;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.cockroachlabs.data.annotation.FollowerRead;
import com.cockroachlabs.petclinic.appointment.Appointment;
import com.cockroachlabs.petclinic.appointment.AppointmentRepository;
import com.cockroachlabs.petclinic.appointment.BookingService;
import com.cockroachlabs.petclinic.clinic.Clinic;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;
import com.cockroachlabs.petclinic.owner.Owner;
import com.cockroachlabs.petclinic.owner.OwnerService;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the starter's {@code @FollowerRead} really runs its method {@code AS OF
 * SYSTEM TIME follower_read_timestamp()} -- for JDBC and for JPA/Hibernate queries -- and
 * that owner search is served as a follower read.
 */
@SpringBootTest(properties = "spring.profiles.active=lon")
@EnabledIfClusterRunning
class FollowerReadTests {

	static final UUID DR_ORTEGA = UUID.fromString("a0000000-0000-4000-8000-000000000004");

	static final UUID JEAN_COLEMAN = UUID.fromString("b0000000-0000-4000-8000-000000000006");

	static final UUID MAX = UUID.fromString("c0000000-0000-4000-8000-000000000008");

	/** follower_read_timestamp() trails the present by about 4.8s. */
	static final Duration FOLLOWER_LAG = Duration.ofSeconds(3);

	/** Comfortably past the follower-read window. */
	static final Duration CATCH_UP = Duration.ofSeconds(6);

	@Autowired
	Probe probe;

	@Autowired
	BookingService bookingService;

	@Autowired
	AppointmentRepository appointments;

	@Autowired
	OwnerService ownerService;

	@Autowired
	ClinicRepository clinics;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Autowired
	JdbcClient jdbc;

	@Test
	void transactionReadsAtTheFollowerReadTimestamp() {
		Duration staleness = Duration.between(probe.readTimestamp(), Instant.now());

		assertThat(staleness).isBetween(FOLLOWER_LAG, Duration.ofSeconds(10));
	}

	@Test
	void followerReadInsideATransactionLeavesTheCallerCurrentAndWritable() {
		new TransactionTemplate(transactionManager).executeWithoutResult((status) -> {
			assertThat(Duration.between(probe.readTimestamp(), Instant.now())).isGreaterThan(FOLLOWER_LAG);

			// The caller's transaction was suspended, not joined: still current and
			// read-write.
			Instant callerTimestamp = jdbc.sql("SELECT transaction_timestamp()").query(Instant.class).single();
			assertThat(Duration.between(callerTimestamp, Instant.now())).isLessThan(Duration.ofSeconds(1));
			assertThat(jdbc.sql("SHOW transaction_read_only").query(String.class).single()).isEqualTo("off");
		});
	}

	@Test
	void jpaQueriesInsideAFollowerReadAreHistorical() throws InterruptedException {
		Clinic sfo = clinics.getByCode("sfo");
		LocalDate day = LocalDate.now(sfo.getZoneId())
			.plusYears(10)
			.plusDays(ThreadLocalRandom.current().nextInt(20_000));
		Instant slot = day.atTime(LocalTime.of(9, 0)).atZone(sfo.getZoneId()).toInstant();
		Appointment booked = bookingService.book(sfo.getId(), DR_ORTEGA, JEAN_COLEMAN, MAX, slot, "Follower read",
				"test");

		// A current-time read sees the new row; the follower read is still in the past.
		assertThat(appointments.existsById(booked.getId())).isTrue();
		assertThat(probe.appointmentExists(booked.getId())).isFalse();

		Thread.sleep(CATCH_UP.toMillis());
		assertThat(probe.appointmentExists(booked.getId())).isTrue();
	}

	@Test
	void ownerSearchIsAFollowerRead() throws InterruptedException {
		String lastName = "Follower" + ThreadLocalRandom.current().nextInt(1_000_000);
		Owner owner = new Owner();
		owner.setClinicId(clinics.getByCode("lon").getId());
		owner.setFirstName("Test");
		owner.setLastName(lastName);
		owner.setAddress("1 Test St.");
		owner.setCity("London");
		owner.setTelephone("02070000000");
		ownerService.save(null, owner);

		// Too new for the follower-read timestamp...
		assertThat(ownerService.findByLastName(lastName)).isEmpty();

		// ...until the follower-read window passes.
		Thread.sleep(CATCH_UP.toMillis());
		assertThat(ownerService.findByLastName(lastName)).extracting(Owner::getLastName).containsExactly(lastName);
	}

	@TestConfiguration
	static class ProbeConfig {

		@Bean
		Probe probe(JdbcClient jdbc, AppointmentRepository appointments) {
			return new Probe(jdbc, appointments);
		}

	}

	static class Probe {

		private final JdbcClient jdbc;

		private final AppointmentRepository appointments;

		Probe(JdbcClient jdbc, AppointmentRepository appointments) {
			this.jdbc = jdbc;
			this.appointments = appointments;
		}

		@FollowerRead
		public Instant readTimestamp() {
			return transactionTimestamp();
		}

		@FollowerRead
		public boolean appointmentExists(UUID id) {
			return appointments.existsById(id);
		}

		private Instant transactionTimestamp() {
			return jdbc.sql("SELECT transaction_timestamp()").query(Instant.class).single();
		}

	}

}
