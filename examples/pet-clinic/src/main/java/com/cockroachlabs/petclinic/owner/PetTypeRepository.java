package com.cockroachlabs.petclinic.owner;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

public interface PetTypeRepository extends ListCrudRepository<PetType, UUID> {

	List<PetType> findAllByOrderByName();

}
