package com.cockroachlabs.petclinic.appointment;

import java.time.Instant;
import java.util.UUID;

import com.cockroachlabs.data.annotation.CrdbRegion;
import com.cockroachlabs.data.annotation.RegionalByRow;
import com.cockroachlabs.data.multiregion.RegionalByRowListener;
import com.cockroachlabs.petclinic.vet.Vet;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A booked appointment, homed in the region of the clinic it is booked at -- which may
 * differ from the pet's home region (a New York pet visiting London).
 */
@Entity
@Table(name = "appointments")
@RegionalByRow
@EntityListeners(RegionalByRowListener.class)
public class Appointment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private UUID clinicId;

	@ManyToOne
	@JoinColumn(name = "vet_id")
	private Vet vet;

	private UUID petId;

	private Instant startsAt;

	private String description;

	private String bookedBy;

	@Column(insertable = false, updatable = false)
	private Instant bookedAt;

	@CrdbRegion
	@Column(name = "crdb_region", columnDefinition = "crdb_internal_region")
	private String region;

	protected Appointment() {
	}

	Appointment(UUID clinicId, String region, Vet vet, UUID petId, Instant startsAt, String description,
			String bookedBy) {
		this.clinicId = clinicId;
		this.region = region;
		this.vet = vet;
		this.petId = petId;
		this.startsAt = startsAt;
		this.description = description;
		this.bookedBy = bookedBy;
	}

	public UUID getId() {
		return id;
	}

	public UUID getClinicId() {
		return clinicId;
	}

	public Vet getVet() {
		return vet;
	}

	public UUID getPetId() {
		return petId;
	}

	public Instant getStartsAt() {
		return startsAt;
	}

	public String getDescription() {
		return description;
	}

	public String getBookedBy() {
		return bookedBy;
	}

	public Instant getBookedAt() {
		return bookedAt;
	}

	public String getRegion() {
		return region;
	}

}
