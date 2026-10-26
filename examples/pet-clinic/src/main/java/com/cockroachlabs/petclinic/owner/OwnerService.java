package com.cockroachlabs.petclinic.owner;

import java.util.List;
import java.util.UUID;

import com.cockroachlabs.data.annotation.CockroachDB;
import com.cockroachlabs.data.annotation.FollowerRead;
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

	/**
	 * Owner search spans every clinic, so a current-time read would fan out to the
	 * leaseholders in all three regions. As a follower read ({@code AS OF SYSTEM TIME
	 * follower_read_timestamp()}) the local replicas answer it instead; an owner added in
	 * the last few seconds may not show up yet, which is fine for a search box.
	 * <p>
	 * Must not be called inside another transaction: starter 0.1.2's
	 * {@code @FollowerRead} would join it and turn it read-only and historical.
	 */
	@FollowerRead(staleParam = "")
	public List<Owner> findByLastName(String lastName) {
		return owners.findByLastNameStartingWithIgnoreCaseOrderByLastNameAscFirstNameAsc(lastName);
	}

	/**
	 * A current-time read, not a follower read: after booking or editing, the owner page
	 * must show the change immediately.
	 */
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
