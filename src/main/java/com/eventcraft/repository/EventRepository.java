package com.eventcraft.repository;

import com.eventcraft.model.ChecklistItem;
import com.eventcraft.model.Event;
import com.eventcraft.model.EventPage;
import com.eventcraft.model.EventStatus;
import com.eventcraft.model.RundownItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public class EventRepository {

    private final JdbcTemplate jdbc;

    public EventRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private final RowMapper<Event> eventMapper = (rs, i) -> {
        Event e = new Event();
        e.setId(rs.getLong("id"));
        e.setName(rs.getString("name"));
        e.setType(rs.getString("type"));
        e.setEventDate(rs.getObject("event_date", LocalDate.class));
        e.setStartTime(rs.getObject("start_time", LocalTime.class));
        e.setEndTime(rs.getObject("end_time", LocalTime.class));
        e.setParticipants(rs.getInt("participants"));
        e.setNotes(rs.getString("notes"));
        e.setStatus(EventStatus.valueOf(rs.getString("status")));
        e.setPromoText(rs.getString("promo_text"));
        return e;
    };

    private final RowMapper<RundownItem> rundownMapper = (rs, i) -> {
        RundownItem r = new RundownItem(rs.getString("start_time"), rs.getString("end_time"),
                rs.getString("title"), rs.getString("description"), rs.getString("pic"));
        r.setId(rs.getLong("id"));
        r.setEventId(rs.getLong("event_id"));
        return r;
    };

    private final RowMapper<ChecklistItem> checklistMapper = (rs, i) -> {
        ChecklistItem c = new ChecklistItem(rs.getString("title"), rs.getString("category"), rs.getString("deadline"));
        c.setId(rs.getLong("id"));
        c.setEventId(rs.getLong("event_id"));
        c.setDone(rs.getBoolean("done"));
        return c;
    };

    // ---------- Event ----------
    public List<Event> findAll(long userId) {
        return jdbc.query("SELECT * FROM eventcraft_event WHERE user_id = ? ORDER BY event_date, start_time", eventMapper, userId);
    }

    public EventPage search(long userId, String query, String status, boolean descending, int page, int pageSize) {
        String filter = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        String statusFilter = status == null ? "" : status;
        String where = " FROM eventcraft_event WHERE user_id = ? AND (? = '' OR LOWER(name) LIKE ?) "
                + "AND (? = '' OR status = ?)";
        String pattern = "%" + filter + "%";
        Long count = jdbc.queryForObject("SELECT COUNT(*)" + where, Long.class,
                userId, filter, pattern, statusFilter, statusFilter);
        long totalItems = count == null ? 0 : count;
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / pageSize));
        int currentPage = Math.min(Math.max(1, page), totalPages);
        String direction = descending ? "DESC" : "ASC";
        List<Event> items = jdbc.query("SELECT *" + where + " ORDER BY event_date " + direction
                        + ", start_time " + direction + ", id " + direction + " LIMIT ? OFFSET ?", eventMapper,
                userId, filter, pattern, statusFilter, statusFilter, pageSize, (currentPage - 1) * pageSize);
        return new EventPage(items, currentPage, totalPages, totalItems);
    }

    public Optional<Event> findById(long id, long userId) {
        return jdbc.query("SELECT * FROM eventcraft_event WHERE id = ? AND user_id = ?", eventMapper, id, userId).stream().findFirst();
    }

    public long insert(Event e, long userId) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO eventcraft_event (name, type, event_date, start_time, end_time, participants, notes, status, user_id) "
                            + "VALUES (?,?,?,?,?,?,?,?,?)", new String[]{"ID"});
            ps.setString(1, e.getName());
            ps.setString(2, e.getType());
            ps.setObject(3, e.getEventDate());
            ps.setObject(4, e.getStartTime());
            ps.setObject(5, e.getEndTime());
            ps.setInt(6, e.getParticipants());
            ps.setString(7, e.getNotes());
            ps.setString(8, EventStatus.DRAFT.name());
            ps.setLong(9, userId);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public void update(Event e, long userId) {
        jdbc.update("UPDATE eventcraft_event SET name=?, type=?, event_date=?, start_time=?, end_time=?, participants=?, notes=? WHERE id=? AND user_id=?",
                e.getName(), e.getType(), e.getEventDate(), e.getStartTime(), e.getEndTime(),
                e.getParticipants(), e.getNotes(), e.getId(), userId);
    }

    public void delete(long id, long userId) {
        jdbc.update("DELETE FROM eventcraft_event WHERE id = ? AND user_id = ?", id, userId);
    }

    public void updateStatus(long id, EventStatus status, long userId) {
        jdbc.update("UPDATE eventcraft_event SET status = ? WHERE id = ? AND user_id = ?", status.name(), id, userId);
    }

    public void updatePromo(long id, String text, long userId) {
        jdbc.update("UPDATE eventcraft_event SET promo_text = ? WHERE id = ? AND user_id = ?", text, id, userId);
    }

    // ---------- Rundown ----------
    public List<RundownItem> findRundown(long eventId, long userId) {
        return jdbc.query("SELECT r.* FROM rundown_item r JOIN eventcraft_event e ON e.id = r.event_id "
                + "WHERE r.event_id = ? AND e.user_id = ? ORDER BY r.start_time, r.id", rundownMapper, eventId, userId);
    }

    @Transactional
    public void replaceRundown(long eventId, List<RundownItem> items, long userId) {
        jdbc.update("DELETE FROM rundown_item WHERE event_id = ? AND EXISTS "
                + "(SELECT 1 FROM eventcraft_event e WHERE e.id = ? AND e.user_id = ?)", eventId, eventId, userId);
        for (RundownItem r : items) {
            jdbc.update("INSERT INTO rundown_item (event_id, start_time, end_time, title, description, pic) "
                    + "SELECT e.id, ?, ?, ?, ?, ? FROM eventcraft_event e WHERE e.id = ? AND e.user_id = ?",
                    r.getStartTime(), r.getEndTime(), r.getTitle(), r.getDescription(), r.getPic(), eventId, userId);
        }
    }

    public void deleteRundownItem(long id, long eventId, long userId) {
        jdbc.update("DELETE FROM rundown_item WHERE id = ? AND event_id = ? AND EXISTS "
                + "(SELECT 1 FROM eventcraft_event e WHERE e.id = rundown_item.event_id AND e.user_id = ?)", id, eventId, userId);
    }

    // ---------- Checklist ----------
    public List<ChecklistItem> findChecklist(long eventId, long userId) {
        return jdbc.query("SELECT c.* FROM checklist_item c JOIN eventcraft_event e ON e.id = c.event_id "
                + "WHERE c.event_id = ? AND e.user_id = ? ORDER BY c.deadline, c.id", checklistMapper, eventId, userId);
    }

    @Transactional
    public void replaceChecklist(long eventId, List<ChecklistItem> items, long userId) {
        jdbc.update("DELETE FROM checklist_item WHERE event_id = ? AND EXISTS "
                + "(SELECT 1 FROM eventcraft_event e WHERE e.id = ? AND e.user_id = ?)", eventId, eventId, userId);
        for (ChecklistItem c : items) {
            jdbc.update("INSERT INTO checklist_item (event_id, title, category, deadline, done) "
                    + "SELECT e.id, ?, ?, ?, FALSE FROM eventcraft_event e WHERE e.id = ? AND e.user_id = ?",
                    c.getTitle(), c.getCategoryLabel(), c.getDeadline(), eventId, userId);
        }
    }

    public void toggleChecklist(long id, long eventId, long userId) {
        jdbc.update("UPDATE checklist_item SET done = NOT done WHERE id = ? AND event_id = ? AND EXISTS "
                + "(SELECT 1 FROM eventcraft_event e WHERE e.id = checklist_item.event_id AND e.user_id = ?)", id, eventId, userId);
    }
}
