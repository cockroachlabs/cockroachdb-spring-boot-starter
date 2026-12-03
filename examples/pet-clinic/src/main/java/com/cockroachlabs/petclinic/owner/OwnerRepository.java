package com.cockroachlabs.petclinic.owner;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

public interface OwnerRepository extends ListCrudRepository<Owner, UUID> {

	/**
	 * Owner search spans every clinic, so it reads from all three regions. That is the
	 * honest cost of a global search over REGIONAL BY ROW data.
	 */
	List<Owner> findByLastNameStartingWithIgnoreCaseOrderByLastNameAscFirstNameAsc(String lastName);

	default Owner getOwner(UUID id) {
		return findById(id).orElseThrow(() -> new IllegalArgumentException("Unknown owner: " + id));
	}

}
