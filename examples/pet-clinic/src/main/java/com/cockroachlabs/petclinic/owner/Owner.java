package com.cockroachlabs.petclinic.owner;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.cockroachlabs.data.annotation.CrdbRegion;
import com.cockroachlabs.data.annotation.RegionalByRow;
import com.cockroachlabs.data.multiregion.RegionalByRowListener;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * A pet owner, homed in the region of their clinic (REGIONAL BY ROW).
 */
@Entity
@Table(name = "owners")
@RegionalByRow
@EntityListeners(RegionalByRowListener.class)
public class Owner {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@NotNull
	private UUID clinicId;

	@NotBlank
	private String firstName;

	@NotBlank
	private String lastName;

	@NotBlank
	private String address;

	@NotBlank
	private String city;

	@NotBlank
	@Pattern(regexp = "\\d{10,11}", message = "must be 10 or 11 digits")
	private String telephone;

	@CrdbRegion
	@Column(name = "crdb_region", columnDefinition = "crdb_internal_region")
	private String region;

	@OneToMany(mappedBy = "owner", cascade = CascadeType.ALL, fetch = FetchType.EAGER, orphanRemoval = true)
	@OrderBy("name")
	private List<Pet> pets = new ArrayList<>();

	public UUID getId() {
		return id;
	}

	public boolean isNew() {
		return id == null;
	}

	public UUID getClinicId() {
		return clinicId;
	}

	public void setClinicId(UUID clinicId) {
		this.clinicId = clinicId;
	}

	public String getFirstName() {
		return firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String city) {
		this.city = city;
	}

	public String getTelephone() {
		return telephone;
	}

	public void setTelephone(String telephone) {
		this.telephone = telephone;
	}

	public String getRegion() {
		return region;
	}

	/**
	 * Re-homes this owner and all of their pets. Changing crdb_region physically moves
	 * the rows to the new region's replicas.
	 */
	public void setRegion(String region) {
		this.region = region;
		pets.forEach(pet -> pet.setRegion(region));
	}

	public List<Pet> getPets() {
		return pets;
	}

	public Pet getPet(UUID petId) {
		return pets.stream()
			.filter(pet -> pet.getId().equals(petId))
			.findFirst()
			.orElseThrow(() -> new IllegalArgumentException("Owner " + id + " has no pet " + petId));
	}

	public void addPet(Pet pet) {
		pet.setOwner(this);
		pet.setRegion(region);
		pets.add(pet);
	}

}
