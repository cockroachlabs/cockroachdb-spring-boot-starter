package com.cockroachlabs.petclinic.system;

import com.cockroachlabs.petclinic.clinic.ClinicRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class WelcomeController {

	private final ClinicRepository clinics;

	WelcomeController(ClinicRepository clinics) {
		this.clinics = clinics;
	}

	@GetMapping("/")
	String welcome(Model model) {
		model.addAttribute("clinics", clinics.findAllByOrderByCode());
		return "welcome";
	}

	@GetMapping("/login")
	String login() {
		return "login";
	}

}
