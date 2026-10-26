package com.cockroachlabs.petclinic.system;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.cockroachlabs.petclinic.clinic.Clinic;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Model attributes every page uses. Clinics live in a GLOBAL table, so reading them on
 * every request is a local read in every region.
 */
@ControllerAdvice
class InstanceModelAdvice {

	private final InstanceInfo instance;

	private final ClinicRepository clinics;

	InstanceModelAdvice(InstanceInfo instance, ClinicRepository clinics) {
		this.instance = instance;
		this.clinics = clinics;
	}

	@ModelAttribute("instance")
	InstanceInfo instance() {
		return instance;
	}

	@ModelAttribute("clinicsById")
	Map<UUID, Clinic> clinicsById() {
		Map<UUID, Clinic> byId = new LinkedHashMap<>();
		clinics.findAllByOrderByCode().forEach(clinic -> byId.put(clinic.getId(), clinic));
		return byId;
	}

}
