package com.cockroachlabs.petclinic.appointment;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

	/**
	 * Booked slots for one clinic and day; crdb_region pins the read to one partition.
	 */
	@Query("""
			SELECT a FROM Appointment a
			WHERE a.region = :region AND a.clinicId = :clinicId
			  AND a.startsAt >= :from AND a.startsAt < :to""")
	List<Appointment> findBooked(@Param("region") String region, @Param("clinicId") UUID clinicId,
			@Param("from") Instant from, @Param("to") Instant to);

	/**
	 * Locks the slot row (if any) for the rest of the booking transaction. This is a
	 * consistent, current-time read: it is served by the range's leaseholder, never a
	 * follower.
	 */
	@Query(value = """
			SELECT id FROM appointments
			WHERE crdb_region = :region AND vet_id = :vetId AND starts_at = :startsAt
			FOR UPDATE""", nativeQuery = true)
	List<UUID> lockSlot(@Param("region") String region, @Param("vetId") UUID vetId,
			@Param("startsAt") Instant startsAt);

	List<Appointment> findByPetIdInOrderByStartsAtDesc(Collection<UUID> petIds);

}
