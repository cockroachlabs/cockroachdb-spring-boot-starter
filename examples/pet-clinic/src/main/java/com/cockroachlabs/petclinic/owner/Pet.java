package com.cockroachlabs.petclinic.owner;

import java.time.LocalDate;
import java.util.UUID;

import com.cockroachlabs.data.annotation.CrdbRegion;
import com.cockroachlabs.data.annotation.RegionalByRow;
import com.cockroachlabs.data.multiregion.RegionalByRowListener;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import org.springframework.format.annotation.DateTimeFormat;

/**
 * A pet, always homed in the same region as its owner.
 */
@Entity
@Table(name = "pets")
@RegionalByRow
@EntityListeners(RegionalByRowListener.class)
public class Pet {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@NotBlank
	private String name;

	@NotNull
	@PastOrPresent
	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	private LocalDate birthDate;

	@NotNull
	@ManyToOne
	@JoinColumn(name = "type_id")
	private PetType type;

	@ManyToOne
	@JoinColumn(name = "owner_id")
	private Owner owner;

	@CrdbRegion
	@Column(name = "crdb_region", columnDefinition = "crdb_internal_region")
	private String region;

	public UUID getId() {
		return id;
	}

	public boolean isNew() {
		return id == null;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public LocalDate getBirthDate() {
		return birthDate;
	}

	public void setBirthDate(LocalDate birthDate) {
		this.birthDate = birthDate;
	}

	public PetType getType() {
		return type;
	}

	public void setType(PetType type) {
		this.type = type;
	}

	public Owner getOwner() {
		return owner;
	}

	void setOwner(Owner owner) {
		this.owner = owner;
	}

	public String getRegion() {
		return region;
	}

	void setRegion(String region) {
		this.region = region;
	}

}
