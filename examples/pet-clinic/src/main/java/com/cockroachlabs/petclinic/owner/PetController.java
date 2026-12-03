package com.cockroachlabs.petclinic.owner;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
class PetController {

	private static final String PET_FORM = "pets/createOrUpdatePetForm";

	private final OwnerService ownerService;

	private final PetTypeRepository petTypes;

	PetController(OwnerService ownerService, PetTypeRepository petTypes) {
		this.ownerService = ownerService;
		this.petTypes = petTypes;
	}

	@GetMapping("/owners/{ownerId}/pets/new")
	String initCreationForm(@PathVariable UUID ownerId, Model model) {
		return showForm(ownerId, new Pet(), model);
	}

	@PostMapping("/owners/{ownerId}/pets/new")
	String processCreationForm(@PathVariable UUID ownerId, @Valid Pet pet, BindingResult result, Model model) {
		if (result.hasErrors()) {
			return showForm(ownerId, pet, model);
		}
		ownerService.savePet(ownerId, null, pet);
		return "redirect:/owners/" + ownerId;
	}

	@GetMapping("/owners/{ownerId}/pets/{petId}/edit")
	String initUpdateForm(@PathVariable UUID ownerId, @PathVariable UUID petId, Model model) {
		return showForm(ownerId, ownerService.getOwner(ownerId).getPet(petId), model);
	}

	@PostMapping("/owners/{ownerId}/pets/{petId}/edit")
	String processUpdateForm(@PathVariable UUID ownerId, @PathVariable UUID petId, @Valid Pet pet, BindingResult result,
			Model model) {
		if (result.hasErrors()) {
			model.addAttribute("petId", petId);
			return showForm(ownerId, pet, model);
		}
		ownerService.savePet(ownerId, petId, pet);
		return "redirect:/owners/" + ownerId;
	}

	private String showForm(UUID ownerId, Pet pet, Model model) {
		model.addAttribute("owner", ownerService.getOwner(ownerId));
		model.addAttribute("pet", pet);
		model.addAttribute("types", petTypes.findAllByOrderByName());
		return PET_FORM;
	}

}
