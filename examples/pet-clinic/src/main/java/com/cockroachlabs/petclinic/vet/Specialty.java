package com.cockroachlabs.petclinic.vet;

import java.util.UUID;

import com.cockroachlabs.data.annotation.GlobalTable;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "specialties")
@GlobalTable
public class Specialty {

	@Id
	private UUID id;

	private String name;

	protected Specialty() {
	}

	public String getName() {
		return name;
	}

}
