package com.eventcraft.service;

import com.eventcraft.model.Event;
import com.eventcraft.model.ChecklistItem;
import com.eventcraft.model.RundownItem;
import com.eventcraft.repository.EventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventServiceTest {

    private CapturingRepository repository;
    private StubTextGenerator aiService;
    private EventService eventService;

    @BeforeEach
    void setUp() {
        repository = new CapturingRepository();
        aiService = new StubTextGenerator();
        eventService = new EventService(repository, aiService, new ObjectMapper(), new GenerationRateLimiter());
    }

    @Test
    void fallbackRundownFitsTheEventAndKeepsEverySessionContiguous() {
        aiService.response = Optional.empty();
        Event event = event(60);

        assertFalse(eventService.generateRundown(event, 1));
        assertRundownFits(event, 6, repository.savedItems);
    }

    @Test
    void fallbackRundownKeepsOpeningAndClosingInAShortEvent() {
        aiService.response = Optional.empty();
        Event event = event(20);

        assertFalse(eventService.generateRundown(event, 1));
        assertRundownFits(event, 4, repository.savedItems);
        assertEquals("Registrasi Peserta", repository.savedItems.get(0).getTitle());
        assertEquals("Penutupan", repository.savedItems.get(3).getTitle());
    }

    @Test
    void invalidAiRundownIsRejectedAndReplacedWithAValidFallback() {
        aiService.response = Optional.of("""
                [{"start":"08:00","end":"08:30","title":"Pembukaan","description":"Pembukaan acara","pic":"Panitia"}]
                """);
        Event event = event(60);

        assertFalse(eventService.generateRundown(event, 1));
        assertRundownFits(event, 6, repository.savedItems);
    }

    @Test
    void validAiRundownIsSavedAsGenerated() {
        aiService.response = Optional.of("""
                [
                  {"start":"08:00","end":"09:00","title":"Sesi utama","description":"Materi acara","pic":"Divisi acara"},
                  {"start":"09:00","end":"10:00","title":"Penutupan","description":"Penutup acara","pic":"Panitia"}
                ]
                """);
        Event event = event(120);

        assertTrue(eventService.generateRundown(event, 1));
        assertRundownFits(event, 2, repository.savedItems);
    }

    @Test
    void checklistWithDeadlineAfterTheEventIsReplacedWithFallbackTasks() {
        aiService.response = Optional.of("""
                [{"title":"Konfirmasi lokasi","category":"Perlengkapan","deadline":"2026-12-11"}]
                """);
        Event event = event(120);

        assertFalse(eventService.generateChecklist(event, 1));
        assertTrue(repository.savedChecklist.size() > 0);
        assertTrue(repository.savedChecklist.stream().allMatch(item ->
                !java.time.LocalDate.parse(item.getDeadline()).isAfter(event.getEventDate())));
    }

    @Test
    void checklistWithUnknownCategoryIsReplacedWithFallbackTasks() {
        aiService.response = Optional.of("""
                [{"title":"Konfirmasi lokasi","category":"Kategori asing","deadline":"2026-12-09"}]
                """);
        Event event = event(120);

        assertFalse(eventService.generateChecklist(event, 1));
        assertTrue(repository.savedChecklist.stream().allMatch(item ->
                List.of("Perlengkapan", "Konsumsi", "Dokumentasi", "Perizinan", "Publikasi", "Acara")
                        .contains(item.getCategoryLabel())));
    }

    private void assertRundownFits(Event event, int expectedSize, List<RundownItem> items) {
        assertEquals(expectedSize, items.size());
        assertEquals(event.getStartTime().toString(), items.get(0).getStartTime());
        assertEquals(event.getEndTime().toString(), items.get(items.size() - 1).getEndTime());
        for (int i = 1; i < items.size(); i++) {
            assertEquals(items.get(i - 1).getEndTime(), items.get(i).getStartTime());
        }
    }

    private Event event(int durationMinutes) {
        Event event = new Event();
        event.setId(1L);
        event.setName("Seminar Teknologi");
        event.setType("Seminar");
        event.setEventDate(LocalDate.of(2026, 12, 10));
        event.setStartTime(LocalTime.of(8, 0));
        event.setEndTime(LocalTime.of(8, 0).plusMinutes(durationMinutes));
        event.setParticipants(50);
        return event;
    }

    private static class CapturingRepository extends EventRepository {
        private List<RundownItem> savedItems;
        private List<ChecklistItem> savedChecklist;

        private CapturingRepository() {
            super(null);
        }

        @Override
        public void replaceRundown(long eventId, List<RundownItem> items, long userId) {
            savedItems = items;
        }

        @Override
        public void replaceChecklist(long eventId, List<ChecklistItem> items, long userId) {
            savedChecklist = items;
        }
    }

    private static class StubTextGenerator implements TextGenerator {
        private Optional<String> response = Optional.empty();

        @Override
        public boolean isEnabled() { return false; }
        @Override public AiStatus getStatus() { return AiStatus.TIDAK_ADA_KEY; }
        @Override public String getStatusReason() { return "GEMINI_API_KEY kosong"; }
        @Override public String getModel() { return "gemini-2.5-flash"; }
        @Override public boolean hasKey() { return false; }
        @Override public int getKeyLength() { return 0; }

        @Override
        public Optional<String> generate(String systemInstruction, String prompt, boolean json) {
            return response;
        }
    }
}
