package com.cockroachlabs.petclinic.vet;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.cockroachlabs.data.annotation.CrdbRegion;
import com.cockroachlabs.data.annotation.RegionalByRow;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

/**
 * A vet works at exactly one clinic and is homed in that clinic's region. Vets are seed
 * data in this demo, so the entity is never written.
 */
@Entity
@Table(name = "vets")
@RegionalByRow
public class Vet {

	@Id
	private UUID id;

	private UUID clinicId;

	private String firstName;

	private String lastName;

	@CrdbRegion
	@Column(name = "crdb_region", columnDefinition = "crdb_internal_region", insertable = false, updatable = false)
	private String region;

	@ManyToMany(fetch = FetchType.EAGER)
	@JoinTable(name = "vet_specialties", joinColumns = @JoinColumn(name = "vet_id"),
			inverseJoinColumns = @JoinColumn(name = "specialty_id"))
	private Set<Specialty> specialties = new HashSet<>();

	protected Vet() {
	}

	public UUID getId() {
		return id;
	}

	public UUID getClinicId() {
		return clinicId;
	}

	public String getFirstName() {
		return firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public String getName() {
		return firstName + " " + lastName;
	}

	public String getRegion() {
		return region;
	}

	public Set<Specialty> getSpecialties() {
		return specialties;
	}

}
