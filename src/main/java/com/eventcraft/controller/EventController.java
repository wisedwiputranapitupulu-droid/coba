package com.eventcraft.controller;

import com.eventcraft.model.Event;
import com.eventcraft.model.EventPage;
import com.eventcraft.model.EventStatus;
import com.eventcraft.model.AppUser;
import com.eventcraft.repository.UserRepository;
import com.eventcraft.service.EventService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Controller
public class EventController {

    private static final List<String> TYPES = List.of("Seminar", "Wisuda", "Lomba", "Gathering", "Workshop", "Rapat Besar");
    private static final List<EventStatus> STATUSES = List.of(EventStatus.values());

    private final EventService service;
    private final UserRepository users;

    public EventController(EventService service, UserRepository users) {
        this.service = service;
        this.users = users;
    }

    @ModelAttribute("types")
    public List<String> types() { return TYPES; }

    @ModelAttribute("statuses")
    public List<EventStatus> statuses() { return STATUSES; }

    @ModelAttribute("aiEnabled")
    public boolean aiEnabled() { return service.isAiEnabled(); }
    @ModelAttribute("aiStatus")
    public com.eventcraft.service.AiStatus aiStatus() { return service.getAiStatus(); }
    @ModelAttribute("aiStatusReason")
    public String aiStatusReason() { return service.getAiStatusReason(); }

    @ModelAttribute("fullName")
    public String fullName(Authentication authentication) {
        return currentUser(authentication).getFullName();
    }

    @GetMapping("/")
    public String index(Authentication authentication, Model model,
                        @RequestParam(defaultValue = "") String q,
                        @RequestParam(defaultValue = "") String status,
                        @RequestParam(defaultValue = "asc") String order,
                        @RequestParam(defaultValue = "1") int page) {
        long userId = userId(authentication);
        List<Event> events = service.findAll(userId);
        String selectedStatus = STATUSES.stream().anyMatch(value -> value.name().equals(status)) ? status : "";
        boolean descending = "desc".equalsIgnoreCase(order);
        EventPage eventPage = service.search(userId, q, selectedStatus, descending, page);
        model.addAttribute("events", events);
        model.addAttribute("eventPage", eventPage);
        model.addAttribute("searchQuery", q);
        model.addAttribute("selectedStatus", selectedStatus);
        model.addAttribute("sortOrder", descending ? "desc" : "asc");
        model.addAttribute("totalEventCount", events.size());
        model.addAttribute("upcomingEventCount", events.stream()
                .filter(event -> !event.getEventDate().isBefore(LocalDate.now())).count());
        model.addAttribute("completedEventCount", events.stream()
                .filter(event -> EventStatus.SELESAI == event.getStatus()).count());
        return "index";
    }

    @GetMapping("/events/{id}/rundown.csv")
    public ResponseEntity<byte[]> exportRundown(@PathVariable long id, Authentication authentication) {
        long userId = userId(authentication);
        Event event = requireEvent(id, userId);
        byte[] content = service.rundownCsv(event, userId).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"rundown-" + id + ".csv\"")
                .contentType(new MediaType("text", "csv"))
                .body(content);
    }

    @GetMapping("/events/new")
    public String newForm(Model model) {
        Event e = new Event();
        e.setEventDate(LocalDate.now().plusDays(14));
        e.setStartTime(LocalTime.of(8, 0));
        e.setEndTime(LocalTime.of(12, 0));
        model.addAttribute("event", e);
        return "form";
    }

    @GetMapping("/events/{id}/edit")
    public String edit(@PathVariable long id, Authentication authentication, Model model) {
        return service.find(id, userId(authentication)).map(e -> {
            model.addAttribute("event", e);
            return "form";
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/events")
    public String save(@Valid @ModelAttribute("event") Event event, BindingResult br,
                       Authentication authentication, RedirectAttributes ra) {
        long userId = userId(authentication);
        if (event.getId() != null && service.find(event.getId(), userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (br.hasErrors()) return "form";
        long id = service.save(event, userId);
        ra.addFlashAttribute("message", "Acara berhasil disimpan.");
        return "redirect:/events/" + id;
    }

    @GetMapping("/events/{id}")
    public String detail(@PathVariable long id, Authentication authentication, Model model) {
        long userId = userId(authentication);
        return service.find(id, userId).map(e -> {
            model.addAttribute("event", e);
            model.addAttribute("rundown", service.rundown(id, userId));
            model.addAttribute("checklist", service.checklist(id, userId));
            return "detail";
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/events/{id}/delete")
    public String delete(@PathVariable long id, Authentication authentication, RedirectAttributes ra) {
        long userId = userId(authentication);
        requireEvent(id, userId);
        service.delete(id, userId);
        ra.addFlashAttribute("message", "Acara dihapus.");
        return "redirect:/";
    }

    @PostMapping("/events/{id}/status")
    public String status(@PathVariable long id, @RequestParam String status, Authentication authentication) {
        long userId = userId(authentication);
        requireEvent(id, userId);
        try {
            service.updateStatus(id, EventStatus.valueOf(status), userId);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status acara tidak valid.");
        }
        return "redirect:/events/" + id;
    }

    @PostMapping("/events/{id}/generate-rundown")
    public String genRundown(@PathVariable long id, Authentication authentication, RedirectAttributes ra) {
        long userId = userId(authentication);
        Event event = requireEvent(id, userId);
        ra.addFlashAttribute("message", generationMessage(
                service.generateRundown(event, userId), "Rundown", "Rundown"));
        return "redirect:/events/" + id;
    }

    @PostMapping("/events/{id}/generate-checklist")
    public String genChecklist(@PathVariable long id, Authentication authentication, RedirectAttributes ra) {
        long userId = userId(authentication);
        Event event = requireEvent(id, userId);
        ra.addFlashAttribute("message", generationMessage(
                service.generateChecklist(event, userId), "Checklist", "Checklist"));
        return "redirect:/events/" + id;
    }

    @PostMapping("/events/{id}/generate-promo")
    public String genPromo(@PathVariable long id, Authentication authentication, RedirectAttributes ra) {
        long userId = userId(authentication);
        Event event = requireEvent(id, userId);
        ra.addFlashAttribute("message", generationMessage(
                service.generatePromo(event, userId), "Teks promosi", "Materi promosi"));
        return "redirect:/events/" + id;
    }

    @PostMapping("/events/{eventId}/checklist/{id}/toggle")
    public String toggle(@PathVariable long eventId, @PathVariable long id, Authentication authentication) {
        long userId = userId(authentication);
        requireEvent(eventId, userId);
        service.toggleChecklist(id, eventId, userId);
        return "redirect:/events/" + eventId + "#checklist";
    }

    @PostMapping("/events/{eventId}/rundown/{id}/delete")
    public String deleteRundown(@PathVariable long eventId, @PathVariable long id, Authentication authentication) {
        long userId = userId(authentication);
        requireEvent(eventId, userId);
        service.deleteRundownItem(id, eventId, userId);
        return "redirect:/events/" + eventId + "#rundown";
    }

    private long userId(Authentication authentication) {
        return currentUser(authentication).getId();
    }

    private AppUser currentUser(Authentication authentication) {
        return users.findByEmail(authentication.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Event requireEvent(long id, long userId) {
        return service.find(id, userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private String generationMessage(boolean generatedByAi, String resultName, String fallbackName) {
        if (generatedByAi) return resultName + " dibuat oleh AI (Gemini).";
        String reason = service.getAiStatusReason();
        return fallbackName + " memakai generator bawaan karena: " + reason;
    }
}
