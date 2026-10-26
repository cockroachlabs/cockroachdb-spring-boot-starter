package com.cockroachlabs.petclinic.owner;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.cockroachlabs.petclinic.appointment.Appointment;
import com.cockroachlabs.petclinic.appointment.AppointmentRepository;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;
import com.cockroachlabs.petclinic.system.InstanceInfo;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class OwnerController {

	private static final String OWNER_FORM = "owners/createOrUpdateOwnerForm";

	private final OwnerService ownerService;

	private final ClinicRepository clinics;

	private final AppointmentRepository appointments;

	private final InstanceInfo instance;

	OwnerController(OwnerService ownerService, ClinicRepository clinics, AppointmentRepository appointments,
			InstanceInfo instance) {
		this.ownerService = ownerService;
		this.clinics = clinics;
		this.appointments = appointments;
		this.instance = instance;
	}

	@GetMapping("/owners/find")
	String initFindForm() {
		return "owners/findOwners";
	}

	@GetMapping("/owners")
	String processFindForm(@RequestParam(defaultValue = "") String lastName, Model model) {
		List<Owner> results = ownerService.findByLastName(lastName);
		if (results.size() == 1 && !lastName.isBlank()) {
			return "redirect:/owners/" + results.getFirst().getId();
		}
		model.addAttribute("lastName", lastName);
		model.addAttribute("owners", results);
		model.addAttribute("clinics", clinics.findAllByOrderByCode());
		return "owners/ownersList";
	}

	@GetMapping("/owners/new")
	String initCreationForm(Model model) {
		Owner owner = new Owner();
		owner.setClinicId(clinics.getByCode(instance.clinic()).getId());
		return showForm(owner, model);
	}

	@PostMapping("/owners/new")
	String processCreationForm(@Valid Owner owner, BindingResult result, Model model) {
		if (result.hasErrors()) {
			return showForm(owner, model);
		}
		return "redirect:/owners/" + ownerService.save(null, owner).getId();
	}

	@GetMapping("/owners/{ownerId}/edit")
	String initUpdateForm(@PathVariable UUID ownerId, Model model) {
		return showForm(ownerService.getOwner(ownerId), model);
	}

	@PostMapping("/owners/{ownerId}/edit")
	String processUpdateForm(@PathVariable UUID ownerId, @Valid Owner owner, BindingResult result, Model model) {
		if (result.hasErrors()) {
			model.addAttribute("ownerId", ownerId);
			return showForm(owner, model);
		}
		ownerService.save(ownerId, owner);
		return "redirect:/owners/" + ownerId;
	}

	@GetMapping("/owners/{ownerId}")
	String showOwner(@PathVariable UUID ownerId, Model model) {
		Owner owner = ownerService.getOwner(ownerId);
		model.addAttribute("owner", owner);
		model.addAttribute("clinic", clinics.getClinic(owner.getClinicId()));
		model.addAttribute("clinics", clinics.findAllByOrderByCode());
		model.addAttribute("appointmentsByPet",
				appointments.findByPetIdInOrderByStartsAtDesc(owner.getPets().stream().map(Pet::getId).toList())
					.stream()
					.collect(Collectors.groupingBy(Appointment::getPetId)));
		return "owners/ownerDetails";
	}

	private String showForm(Owner owner, Model model) {
		model.addAttribute("owner", owner);
		model.addAttribute("clinics", clinics.findAllByOrderByCode());
		return OWNER_FORM;
	}

}
