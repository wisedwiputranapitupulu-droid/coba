package com.eventcraft.repository;

import com.eventcraft.model.AppUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private AppUser map(java.sql.ResultSet rs) throws java.sql.SQLException {
        AppUser user = new AppUser();
        user.setId(rs.getLong("id"));
        user.setFullName(rs.getString("full_name"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(rs.getString("role"));
        return user;
    }

    public Optional<AppUser> findByEmail(String email) {
        return jdbc.query("SELECT * FROM app_user WHERE email = ?", rs -> rs.next()
                ? Optional.of(map(rs)) : Optional.empty(), email.toLowerCase(java.util.Locale.ROOT));
    }

    public boolean existsByEmail(String email) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE email = ?",
                Integer.class, email.toLowerCase(java.util.Locale.ROOT));
        return count != null && count > 0;
    }

    public long count() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM app_user", Long.class);
        return count == null ? 0 : count;
    }

    public long insert(String name, String email, String hash) {
        jdbc.update("INSERT INTO app_user (full_name, email, password_hash) VALUES (?, ?, ?)",
                name.trim(), email.trim().toLowerCase(java.util.Locale.ROOT), hash);
        return jdbc.queryForObject("SELECT id FROM app_user WHERE email = ?", Long.class,
                email.trim().toLowerCase(java.util.Locale.ROOT));
    }

    public void assignLegacyEvents(long userId) {
        jdbc.update("UPDATE eventcraft_event SET user_id = ? WHERE user_id IS NULL", userId);
    }

    public void updateName(long id, String name) {
        jdbc.update("UPDATE app_user SET full_name = ? WHERE id = ?", name.trim(), id);
    }

    public void updatePassword(long id, String hash) {
        jdbc.update("UPDATE app_user SET password_hash = ? WHERE id = ?", hash, id);
    }
}
