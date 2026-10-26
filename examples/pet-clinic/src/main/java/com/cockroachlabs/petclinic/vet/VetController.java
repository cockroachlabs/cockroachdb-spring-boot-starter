package com.cockroachlabs.petclinic.vet;

import java.util.stream.Collectors;

import com.cockroachlabs.data.annotation.FollowerRead;
import com.cockroachlabs.petclinic.clinic.ClinicRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class VetController {

	private final VetRepository vets;

	private final ClinicRepository clinics;

	VetController(VetRepository vets, ClinicRepository clinics) {
		this.vets = vets;
		this.clinics = clinics;
	}

	/** The vet directory spans all regions; a few seconds of staleness is fine. */
	@GetMapping("/vets")
	@FollowerRead(staleParam = "")
	public String showVetList(Model model) {
		model.addAttribute("clinics", clinics.findAllByOrderByCode());
		model.addAttribute("vetsByClinic",
				vets.findAllByOrderByClinicIdAscLastNameAsc()
					.stream()
					.collect(Collectors.groupingBy(Vet::getClinicId)));
		return "vets/vetList";
	}

}
