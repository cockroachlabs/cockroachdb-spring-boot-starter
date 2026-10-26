package com.cockroachlabs.petclinic.appointment;

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.cockroachlabs.petclinic.clinic.ClinicRepository;
import com.cockroachlabs.petclinic.owner.Owner;
import com.cockroachlabs.petclinic.owner.OwnerService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * PetClinic's "Add Visit" flow, reimagined as booking a vet's time slot: browse
 * availability with a follower read, then book against the leaseholder.
 */
@Controller
class AppointmentController {

	private final AvailabilityService availabilityService;

	private final BookingService bookingService;

	private final OwnerService ownerService;

	private final ClinicRepository clinics;

	private final RangeInspector ranges;

	AppointmentController(AvailabilityService availabilityService, BookingService bookingService,
			OwnerService ownerService, ClinicRepository clinics, RangeInspector ranges) {
		this.availabilityService = availabilityService;
		this.bookingService = bookingService;
		this.ownerService = ownerService;
		this.clinics = clinics;
		this.ranges = ranges;
	}

	/** Clinic calendar without a pet: just browse. */
	@GetMapping("/clinics/{code}/availability")
	String availability(@PathVariable String code,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
			Model model) {
		UUID clinicId = clinics.getByCode(code).getId();
		LocalDate day = date != null ? date : today(clinicId);
		model.addAttribute("availability", availabilityService.availability(clinicId, day));
		model.addAttribute("clinics", clinics.findAllByOrderByCode());
		return "appointments/availability";
	}

	/** Pick a slot for a specific pet; defaults to the owner's home clinic. */
	@GetMapping("/owners/{ownerId}/pets/{petId}/visits/new")
	String initNewVisit(@PathVariable UUID ownerId, @PathVariable UUID petId,
			@RequestParam(required = false) UUID clinicId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
			Model model) {
		Owner owner = ownerService.getOwner(ownerId);
		UUID clinic = clinicId != null ? clinicId : owner.getClinicId();
		LocalDate day = date != null ? date : today(clinic);
		model.addAttribute("owner", owner);
		model.addAttribute("pet", owner.getPet(petId));
		model.addAttribute("availability", availabilityService.availability(clinic, day));
		model.addAttribute("clinics", clinics.findAllByOrderByCode());
		return "appointments/availability";
	}

	/**
	 * @param slot the pressed slot button, {@code <vetId>|<startsAt>}
	 */
	@PostMapping("/owners/{ownerId}/pets/{petId}/visits/new")
	String book(@PathVariable UUID ownerId, @PathVariable UUID petId, @RequestParam UUID clinicId,
			@RequestParam String slot, @RequestParam(defaultValue = "Check-up") String description, Principal principal,
			RedirectAttributes redirect) {
		String[] parts = slot.split("\\|", 2);
		UUID vetId = UUID.fromString(parts[0]);
		Instant startsAt = Instant.parse(parts[1]);
		try {
			long start = System.nanoTime();
			Appointment appointment = bookingService.book(clinicId, vetId, ownerId, petId, startsAt,
					description.isBlank() ? "Check-up" : description, principal.getName());
			Duration took = Duration.ofNanos(System.nanoTime() - start);
			String petName = ownerService.getOwner(ownerId).getPet(petId).getName();
			redirect.addFlashAttribute("receipt", new BookingReceipt(appointment, petName,
					ranges.leaseholderOf(appointment), ranges.gatewayRegion(), took));
			return "redirect:/owners/" + ownerId;
		}
		catch (SlotTakenException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
			LocalDate day = startsAt.atZone(clinics.getClinic(clinicId).getZoneId()).toLocalDate();
			return "redirect:/owners/" + ownerId + "/pets/" + petId + "/visits/new?clinicId=" + clinicId + "&date="
					+ day;
		}
	}

	private LocalDate today(UUID clinicId) {
		return LocalDate.now(clinics.getClinic(clinicId).getZoneId());
	}

}
