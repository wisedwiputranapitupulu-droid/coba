package com.eventcraft.controller;

import com.eventcraft.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eventcraft.ai.api-key="
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EventControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AccountService accounts;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void resetDatabase() {
        jdbc.update("DELETE FROM eventcraft_event");
        jdbc.update("DELETE FROM app_user");
        accounts.register("Pemilik Tes", "owner@example.com", "StrongPass123");
    }

    @Test
    void unauthenticatedUsersAreRedirectedAndPublicAuthPagesRender() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("http://localhost/login"));
        mockMvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Masuk ke akun")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        mockMvc.perform(get("/register")).andExpect(status().isOk()).andExpect(content().string(containsString("Buat akun")));
    }

    @Test
    void securityHeadersArePresentAndPostWithoutCsrfIsRejected() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Content-Type-Options", "nosniff"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Frame-Options", "DENY"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Referrer-Policy", "same-origin"));

        mockMvc.perform(post("/events/1/status").with(user("owner@example.com").roles("USER"))
                        .param("status", "SELESAI"))
                .andExpect(status().isForbidden());
    }

    @Test
    void eventPagesRenderAndFallbackGeneratorsPersistOnlyForOwner() throws Exception {
        var owner = user("owner@example.com").roles("USER");
        mockMvc.perform(get("/").with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Daftar acara")));

        mockMvc.perform(get("/events/new").with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Buat acara baru")));

        mockMvc.perform(post("/events").with(owner).with(csrf())
                        .param("name", "Seminar Teknologi")
                        .param("type", "Seminar")
                        .param("eventDate", "2026-12-10")
                        .param("startTime", "08:00")
                        .param("endTime", "12:00")
                        .param("participants", "50")
                        .param("notes", "Dua pembicara"))
                .andExpect(status().is3xxRedirection());

        long eventId = jdbc.queryForObject("SELECT id FROM eventcraft_event WHERE name = ?", Long.class, "Seminar Teknologi");
        mockMvc.perform(get("/events/" + eventId).with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Seminar Teknologi")))
                .andExpect(content().string(containsString("10 Des 2026")))
                .andExpect(content().string(containsString("Rundown belum tersedia")));

        mockMvc.perform(post("/events/" + eventId + "/generate-rundown").with(owner).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("message", containsString("generator bawaan")));
        mockMvc.perform(post("/events/" + eventId + "/generate-checklist").with(owner).with(csrf())).andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/events/" + eventId + "/generate-promo").with(owner).with(csrf())).andExpect(status().is3xxRedirection());
        long checklistId = jdbc.queryForObject("SELECT id FROM checklist_item WHERE event_id = ? ORDER BY id FETCH FIRST ROW ONLY",
                Long.class, eventId);
        mockMvc.perform(post("/events/" + eventId + "/checklist/" + checklistId + "/toggle").with(owner).with(csrf()))
                .andExpect(status().is3xxRedirection());
        org.junit.jupiter.api.Assertions.assertTrue(jdbc.queryForObject(
                "SELECT done FROM checklist_item WHERE id = ?", Boolean.class, checklistId));

        mockMvc.perform(get("/events/" + eventId).with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Registrasi Peserta")))
                .andExpect(content().string(containsString("Menyusun proposal dan anggaran acara")))
                .andExpect(content().string(containsString("CAPTION INSTAGRAM")));
        mockMvc.perform(get("/events/" + eventId + "/rundown.csv").with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Waktu Mulai")))
                .andExpect(content().string(containsString("Registrasi Peserta")));
    }

    @Test
    void eventListSearchFilterSortAndPaginationAreAppliedOnTheServer() throws Exception {
        long ownerId = jdbc.queryForObject("SELECT id FROM app_user WHERE email = 'owner@example.com'", Long.class);
        for (int i = 1; i <= 22; i++) {
            jdbc.update("INSERT INTO eventcraft_event (name, type, event_date, start_time, end_time, participants, status, user_id) "
                            + "VALUES (?, 'Seminar', DATE '2026-12-10', TIME '08:00', TIME '09:00', 10, ?, ?)",
                    "Seminar " + i, i % 2 == 0 ? "SELESAI" : "DRAFT", ownerId);
        }

        var owner = user("owner@example.com").roles("USER");
        mockMvc.perform(get("/").param("q", "Seminar").param("status", "DRAFT")
                        .param("order", "desc").param("page", "1").with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Seminar 21")))
                .andExpect(content().string(containsString("Halaman 1 dari 2")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Seminar 1</a>"))));

        mockMvc.perform(get("/").param("q", "Seminar").param("status", "DRAFT")
                        .param("order", "desc").param("page", "2").with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Seminar 1")))
                .andExpect(content().string(containsString("Halaman 2 dari 2")));

        mockMvc.perform(get("/").param("q", "Seminar").param("status", "SELESAI")
                        .param("order", "asc").param("page", "1").with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Seminar 2</a>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Seminar 21"))));
    }

    @Test
    void anotherUserCannotReadOrModifyAnEvents() throws Exception {
        jdbc.update("INSERT INTO eventcraft_event (name, type, event_date, start_time, end_time, participants, user_id) "
                + "VALUES ('Private Event', 'Seminar', DATE '2026-12-10', TIME '08:00', TIME '09:00', 10, "
                + "(SELECT id FROM app_user WHERE email = 'owner@example.com'))");
        long eventId = jdbc.queryForObject("SELECT id FROM eventcraft_event WHERE name = 'Private Event'", Long.class);
        jdbc.update("INSERT INTO rundown_item (event_id, start_time, end_time, title, description, pic) "
                + "VALUES (?, '08:00', '08:30', 'Rahasia', 'Sesi internal', 'Panitia')", eventId);
        jdbc.update("INSERT INTO checklist_item (event_id, title, category, deadline) "
                + "VALUES (?, 'Rahasia', 'Acara', '2026-12-09')", eventId);
        long rundownId = jdbc.queryForObject("SELECT id FROM rundown_item WHERE event_id = ?", Long.class, eventId);
        long checklistId = jdbc.queryForObject("SELECT id FROM checklist_item WHERE event_id = ?", Long.class, eventId);
        accounts.register("Pengguna Kedua", "second@example.com", "OtherPass123");
        var otherUser = user("second@example.com").roles("USER");

        mockMvc.perform(get("/events/" + eventId).with(otherUser))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Halaman tidak ditemukan")));
        mockMvc.perform(post("/events/" + eventId + "/delete").with(otherUser).with(csrf())).andExpect(status().isNotFound());
        mockMvc.perform(get("/events/" + eventId + "/edit").with(otherUser)).andExpect(status().isNotFound());
        mockMvc.perform(get("/events/" + eventId + "/rundown.csv").with(otherUser)).andExpect(status().isNotFound());
        mockMvc.perform(post("/events").with(otherUser).with(csrf())
                        .param("id", String.valueOf(eventId)).param("name", "Diubah pengguna lain")
                        .param("type", "Seminar").param("eventDate", "2026-12-10")
                        .param("startTime", "08:00").param("endTime", "09:00").param("participants", "10"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/events/" + eventId + "/status").with(otherUser).with(csrf())
                        .param("status", "SELESAI"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/events/" + eventId + "/checklist/" + checklistId + "/toggle")
                        .with(otherUser).with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/events/" + eventId + "/rundown/" + rundownId + "/delete")
                        .with(otherUser).with(csrf()))
                .andExpect(status().isNotFound());
        org.junit.jupiter.api.Assertions.assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM eventcraft_event WHERE id = ?", Integer.class, eventId));
        org.junit.jupiter.api.Assertions.assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM rundown_item WHERE id = ?", Integer.class, rundownId));
        org.junit.jupiter.api.Assertions.assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM checklist_item WHERE id = ?", Integer.class, checklistId));
    }

    @Test
    void registrationEnforcesUniqueEmailStrongPasswordAndMatchingConfirmation() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "Nama Baru").param("email", "owner@example.com")
                        .param("password", "StrongPass123").param("confirmPassword", "StrongPass123"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Email sudah terdaftar")));

        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "Nama Baru").param("email", "weak@example.com")
                        .param("password", "password").param("confirmPassword", "password"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Password harus mengandung huruf dan angka")));

        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "Nama Baru").param("email", "mismatch@example.com")
                        .param("password", "StrongPass123").param("confirmPassword", "Different123"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Konfirmasi password harus sama")));

        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "Nama Berhasil").param("email", "new@example.com")
                        .param("password", "StrongPass123").param("confirmPassword", "StrongPass123"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        org.junit.jupiter.api.Assertions.assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM app_user WHERE email = 'new@example.com'", Integer.class));
        String storedHash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE email = 'new@example.com'", String.class);
        org.junit.jupiter.api.Assertions.assertNotEquals("StrongPass123", storedHash);
        org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches("StrongPass123", storedHash));
    }

    @Test
    void registrationAssignsLegacyEventsToTheFirstNewAccount() {
        jdbc.update("DELETE FROM app_user");
        jdbc.update("INSERT INTO eventcraft_event (name, type, event_date, start_time, end_time, participants) "
                + "VALUES ('Acara Lama', 'Seminar', DATE '2026-12-10', TIME '08:00', TIME '09:00', 10)");

        accounts.register("Pemilik Pertama", "first@example.com", "FirstPass123");

        org.junit.jupiter.api.Assertions.assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM eventcraft_event e JOIN app_user u ON u.id = e.user_id "
                        + "WHERE e.name = 'Acara Lama' AND u.email = 'first@example.com'", Integer.class));
    }

    @Test
    void loginLogoutAndProfilePasswordChangeWorkWithCsrf() throws Exception {
        mockMvc.perform(get("/profile").with(user("owner@example.com").roles("USER")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Profil Anda")));
        mockMvc.perform(post("/login").with(csrf()).param("email", "owner@example.com").param("password", "wrong"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?error"));
        mockMvc.perform(post("/login").with(csrf()).param("email", "owner@example.com").param("password", "StrongPass123"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/"));

        mockMvc.perform(post("/profile").with(user("owner@example.com").roles("USER")).with(csrf())
                        .param("fullName", "Nama Diperbarui")
                        .param("currentPassword", "StrongPass123")
                        .param("newPassword", "UpdatedPass123")
                        .param("confirmPassword", "UpdatedPass123"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/profile"));
        String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE email = 'owner@example.com'", String.class);
        org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches("UpdatedPass123", hash));

        mockMvc.perform(post("/logout").with(user("owner@example.com").roles("USER")).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void invalidSameDayScheduleReturnsFormWithValidationMessage() throws Exception {
        mockMvc.perform(post("/events").with(user("owner@example.com").roles("USER")).with(csrf())
                        .param("name", "Acara tidak valid")
                        .param("type", "Seminar")
                        .param("eventDate", "2026-12-10")
                        .param("startTime", "12:00")
                        .param("endTime", "08:00")
                        .param("participants", "10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Jam selesai harus setelah jam mulai pada hari yang sama")));
    }

    @Test
    void participantCountMustRemainWithinConfiguredBounds() throws Exception {
        var owner = user("owner@example.com").roles("USER");
        mockMvc.perform(post("/events").with(owner).with(csrf())
                        .param("name", "Acara nol peserta").param("type", "Seminar")
                        .param("eventDate", "2026-12-10").param("startTime", "08:00")
                        .param("endTime", "09:00").param("participants", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Jumlah peserta minimal 1")));

        mockMvc.perform(post("/events").with(owner).with(csrf())
                        .param("name", "Acara terlalu banyak peserta").param("type", "Seminar")
                        .param("eventDate", "2026-12-10").param("startTime", "08:00")
                        .param("endTime", "09:00").param("participants", "100001"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Jumlah peserta maksimal 100.000")));
    }
}
