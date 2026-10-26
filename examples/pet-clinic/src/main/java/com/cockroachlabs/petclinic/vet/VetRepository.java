package com.cockroachlabs.petclinic.vet;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

public interface VetRepository extends ListCrudRepository<Vet, UUID> {

	/**
	 * Filtering on crdb_region as well as clinic_id lets the optimizer read a single
	 * region's partition instead of all three.
	 */
	@Query("SELECT v FROM Vet v WHERE v.region = :region AND v.clinicId = :clinicId ORDER BY v.lastName")
	List<Vet> findAtClinic(@Param("region") String region, @Param("clinicId") UUID clinicId);

	List<Vet> findAllByOrderByClinicIdAscLastNameAsc();

}
