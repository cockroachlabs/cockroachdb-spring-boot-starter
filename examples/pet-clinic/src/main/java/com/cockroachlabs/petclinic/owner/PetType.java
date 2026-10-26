package com.cockroachlabs.petclinic.owner;

import java.util.UUID;

import com.cockroachlabs.data.annotation.GlobalTable;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "pet_types")
@GlobalTable
public class PetType {

	@Id
	private UUID id;

	private String name;

	protected PetType() {
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

}
