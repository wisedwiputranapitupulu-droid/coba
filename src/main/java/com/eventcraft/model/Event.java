package com.eventcraft.model;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class Event {
    private static final DateTimeFormatter INDONESIAN_DATE =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"));
    private Long id;
    @NotBlank(message = "Nama acara wajib diisi")
    @Size(max = 200, message = "Nama acara maksimal 200 karakter")
    private String name;
    @NotBlank(message = "Jenis acara wajib diisi")
    @Size(max = 50, message = "Jenis acara maksimal 50 karakter")
    private String type;
    @NotNull(message = "Tanggal wajib diisi")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate eventDate;
    @NotNull(message = "Jam mulai wajib diisi")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime startTime;
    @NotNull(message = "Jam selesai wajib diisi")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime endTime;
    @Min(value = 1, message = "Jumlah peserta minimal 1")
    @Max(value = 100000, message = "Jumlah peserta maksimal 100.000")
    private int participants = 50;
    @Size(max = 2000, message = "Catatan maksimal 2.000 karakter")
    private String notes;
    private EventStatus status = EventStatus.DRAFT;
    private String promoText;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getFormattedEventDate() {
        return eventDate == null ? "" : eventDate.format(INDONESIAN_DATE);
    }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public int getParticipants() { return participants; }
    public void setParticipants(int participants) { this.participants = participants; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public EventStatus getStatus() { return status; }
    public void setStatus(EventStatus status) { this.status = status; }
    public String getPromoText() { return promoText; }
    public void setPromoText(String promoText) { this.promoText = promoText; }

    @AssertTrue(message = "Jam selesai harus setelah jam mulai pada hari yang sama")
    public boolean isValidSchedule() {
        return startTime == null || endTime == null || endTime.isAfter(startTime);
    }
}
