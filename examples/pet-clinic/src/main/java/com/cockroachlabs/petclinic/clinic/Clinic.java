package com.cockroachlabs.petclinic.clinic;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import com.cockroachlabs.data.annotation.GlobalTable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A clinic, and the CockroachDB region its data is homed in. Reference data in a GLOBAL
 * table: read locally everywhere, rarely written.
 */
@Entity
@Table(name = "clinics")
@GlobalTable
public class Clinic {

	@Id
	private UUID id;

	/** Short, stable code used in URLs and profiles: nyc, sfo, lon. */
	private String code;

	private String name;

	private String city;

	@Column(columnDefinition = "crdb_internal_region")
	private String region;

	private String timeZone;

	private LocalTime opensAt;

	private LocalTime closesAt;

	private int slotMinutes;

	protected Clinic() {
	}

	public UUID getId() {
		return id;
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

	public String getCity() {
		return city;
	}

	public String getRegion() {
		return region;
	}

	public ZoneId getZoneId() {
		return ZoneId.of(timeZone);
	}

	public String getTimeZone() {
		return timeZone;
	}

	public LocalTime getOpensAt() {
		return opensAt;
	}

	public LocalTime getClosesAt() {
		return closesAt;
	}

	public int getSlotMinutes() {
		return slotMinutes;
	}

}
