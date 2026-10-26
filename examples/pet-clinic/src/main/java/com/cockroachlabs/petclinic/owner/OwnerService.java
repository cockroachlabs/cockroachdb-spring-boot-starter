package com.cockroachlabs.petclinic.owner;

import java.util.List;
import java.util.UUID;

import com.cockroachlabs.data.annotation.CockroachDB;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;

import org.springframework.stereotype.Service;

/**
 * Owner and pet writes. {@code @CockroachDB} runs each method in its own SERIALIZABLE
 * transaction and transparently retries 40001 serialization errors.
 */
@Service
public class OwnerService {

	private final OwnerRepository owners;

	private final ClinicRepository clinics;

	OwnerService(OwnerRepository owners, ClinicRepository clinics) {
		this.owners = owners;
		this.clinics = clinics;
	}

	@CockroachDB(readOnly = true)
	public List<Owner> findByLastName(String lastName) {
		return owners.findByLastNameStartingWithIgnoreCaseOrderByLastNameAscFirstNameAsc(lastName);
	}

	@CockroachDB(readOnly = true)
	public Owner getOwner(UUID id) {
		return owners.getOwner(id);
	}

	/**
	 * Creates or updates an owner, re-homing them (and their pets) if their clinic
	 * changed.
	 */
	@CockroachDB
	public Owner save(UUID id, Owner form) {
		Owner owner = id == null ? form : owners.getOwner(id);
		if (id != null) {
			owner.setFirstName(form.getFirstName());
			owner.setLastName(form.getLastName());
			owner.setAddress(form.getAddress());
			owner.setCity(form.getCity());
			owner.setTelephone(form.getTelephone());
			owner.setClinicId(form.getClinicId());
		}
		owner.setRegion(clinics.getClinic(owner.getClinicId()).getRegion());
		return owners.save(owner);
	}

	@CockroachDB
	public Pet savePet(UUID ownerId, UUID petId, Pet form) {
		Owner owner = owners.getOwner(ownerId);
		Pet pet;
		if (petId == null) {
			pet = form;
			owner.addPet(pet);
		}
		else {
			pet = owner.getPet(petId);
			pet.setName(form.getName());
			pet.setBirthDate(form.getBirthDate());
			pet.setType(form.getType());
		}
		owners.save(owner);
		return pet;
	}

}
