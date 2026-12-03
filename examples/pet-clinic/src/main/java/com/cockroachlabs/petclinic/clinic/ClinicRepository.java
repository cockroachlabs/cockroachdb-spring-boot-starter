package com.cockroachlabs.petclinic.clinic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

public interface ClinicRepository extends ListCrudRepository<Clinic, UUID> {

	List<Clinic> findAllByOrderByCode();

	Optional<Clinic> findByCode(String code);

	default Clinic getByCode(String code) {
		return findByCode(code).orElseThrow(() -> new IllegalArgumentException("Unknown clinic: " + code));
	}

	default Clinic getClinic(UUID id) {
		return findById(id).orElseThrow(() -> new IllegalArgumentException("Unknown clinic: " + id));
	}

}
