CREATE INDEX idx_event_user_id ON eventcraft_event(user_id);
CREATE INDEX idx_event_event_date ON eventcraft_event(event_date);
CREATE INDEX idx_rundown_event_id ON rundown_item(event_id);
CREATE INDEX idx_checklist_event_id ON checklist_item(event_id);

ALTER TABLE eventcraft_event ADD CONSTRAINT chk_event_participants CHECK (participants > 0);
ALTER TABLE eventcraft_event ADD CONSTRAINT chk_event_time_order CHECK (end_time > start_time);
ALTER TABLE eventcraft_event ADD CONSTRAINT chk_event_status CHECK (status IN ('DRAFT', 'BERLANGSUNG', 'SELESAI'));
