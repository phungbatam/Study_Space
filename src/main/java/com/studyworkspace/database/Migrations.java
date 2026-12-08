package com.studyworkspace.database;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Migrations {
    private Migrations() {
    }

    public static Map<Integer, String[]> all() {
        Map<Integer, String[]> migrations = new LinkedHashMap<Integer, String[]>();
        migrations.put(1, new String[]{
            "CREATE TABLE IF NOT EXISTS subjects (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', color TEXT NOT NULL DEFAULT '#6366F1', " +
                "start_date TEXT, goal TEXT NOT NULL DEFAULT '', notes TEXT NOT NULL DEFAULT '', " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS folders (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, " +
                "parent_id INTEGER REFERENCES folders(id) ON DELETE CASCADE, " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS documents (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "folder_id INTEGER REFERENCES folders(id) ON DELETE SET NULL, " +
                "subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL, " +
                "name TEXT NOT NULL, file_path TEXT NOT NULL, storage_mode TEXT NOT NULL DEFAULT 'REFERENCE', " +
                "format TEXT NOT NULL DEFAULT '', file_size INTEGER NOT NULL DEFAULT 0, " +
                "added_at TEXT NOT NULL, updated_at TEXT NOT NULL, notes TEXT NOT NULL DEFAULT '')",
            "CREATE TABLE IF NOT EXISTS schedules (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL, " +
                "title TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', notes TEXT NOT NULL DEFAULT '', " +
                "start_ts TEXT NOT NULL, end_ts TEXT NOT NULL, color TEXT NOT NULL DEFAULT '#6366F1', " +
                "priority TEXT NOT NULL DEFAULT 'MEDIUM', status TEXT NOT NULL DEFAULT 'UPCOMING', " +
                "recurrence TEXT NOT NULL DEFAULT 'NONE', recurrence_interval INTEGER NOT NULL DEFAULT 1, " +
                "custom_days TEXT NOT NULL DEFAULT '', recurrence_end TEXT, " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS tasks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL, " +
                "title TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', notes TEXT NOT NULL DEFAULT '', " +
                "created_at TEXT NOT NULL, due_at TEXT, priority TEXT NOT NULL DEFAULT 'MEDIUM', " +
                "status TEXT NOT NULL DEFAULT 'NOT_STARTED', completed_at TEXT, updated_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS goals (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL, " +
                "name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', " +
                "start_date TEXT, due_date TEXT, progress INTEGER NOT NULL DEFAULT 0, " +
                "status TEXT NOT NULL DEFAULT 'ACTIVE', notes TEXT NOT NULL DEFAULT '', " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS study_sessions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL, " +
                "schedule_id INTEGER REFERENCES schedules(id) ON DELETE CASCADE, " +
                "occurrence_start TEXT, start_ts TEXT NOT NULL, end_ts TEXT NOT NULL, " +
                "duration_minutes INTEGER NOT NULL DEFAULT 0, notes TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS activity_logs (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, entity_type TEXT NOT NULL, entity_id INTEGER NOT NULL DEFAULT 0, " +
                "action TEXT NOT NULL, summary TEXT NOT NULL, created_at TEXT NOT NULL)"
        });
        migrations.put(2, new String[]{
            "CREATE TABLE IF NOT EXISTS schedule_exceptions (" +
                "schedule_id INTEGER NOT NULL REFERENCES schedules(id) ON DELETE CASCADE, " +
                "occurrence_start TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL DEFAULT '', " +
                "is_deleted INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (schedule_id, occurrence_start))",
            "CREATE TABLE IF NOT EXISTS goal_tasks (" +
                "goal_id INTEGER NOT NULL REFERENCES goals(id) ON DELETE CASCADE, " +
                "task_id INTEGER NOT NULL REFERENCES tasks(id) ON DELETE CASCADE, " +
                "PRIMARY KEY (goal_id, task_id))"
        });
        migrations.put(3, new String[]{
            "CREATE INDEX IF NOT EXISTS idx_schedules_start ON schedules(start_ts)",
            "CREATE INDEX IF NOT EXISTS idx_tasks_due ON tasks(due_at)",
            "CREATE INDEX IF NOT EXISTS idx_documents_folder ON documents(folder_id)",
            "CREATE INDEX IF NOT EXISTS idx_activity_created ON activity_logs(created_at)",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('appearance.theme', 'light')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('general.userName', '')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('general.language', 'Vietnamese')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('general.dateFormat', 'dd/MM/yyyy')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('general.startupPage', 'home')"
        });
        migrations.put(4, new String[]{
            "CREATE TABLE IF NOT EXISTS tags (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL UNIQUE, color TEXT NOT NULL DEFAULT '#6366F1', " +
                "created_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS task_tags (" +
                "task_id INTEGER NOT NULL REFERENCES tasks(id) ON DELETE CASCADE, " +
                "tag_id INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE, " +
                "PRIMARY KEY (task_id, tag_id))",
            "CREATE TABLE IF NOT EXISTS document_tags (" +
                "document_id INTEGER NOT NULL REFERENCES documents(id) ON DELETE CASCADE, " +
                "tag_id INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE, " +
                "PRIMARY KEY (document_id, tag_id))",
            "CREATE TABLE IF NOT EXISTS pomodoro_sessions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL, " +
                "task_id INTEGER REFERENCES tasks(id) ON DELETE SET NULL, " +
                "mode TEXT NOT NULL DEFAULT 'FOCUS', start_ts TEXT NOT NULL, end_ts TEXT NOT NULL, " +
                "duration_minutes INTEGER NOT NULL DEFAULT 0, completed INTEGER NOT NULL DEFAULT 0, " +
                "notes TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS reminders (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "task_id INTEGER NOT NULL REFERENCES tasks(id) ON DELETE CASCADE, " +
                "remind_at TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING', " +
                "created_at TEXT NOT NULL, sent_at TEXT)",
            "CREATE INDEX IF NOT EXISTS idx_task_tags_tag ON task_tags(tag_id)",
            "CREATE INDEX IF NOT EXISTS idx_document_tags_tag ON document_tags(tag_id)",
            "CREATE INDEX IF NOT EXISTS idx_pomodoro_start ON pomodoro_sessions(start_ts)",
            "CREATE INDEX IF NOT EXISTS idx_reminders_remind ON reminders(remind_at, status)",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('focus.minutes', '25')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('focus.shortBreakMinutes', '5')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('focus.longBreakMinutes', '15')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('focus.longBreakEvery', '4')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('reminders.enabled', 'true')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('reminders.leadMinutes', '60')"
        });
        migrations.put(5, new String[]{
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('focus.dailyGoalMinutes', '120')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('focus.countdownMinutes', '10')"
        });
        migrations.put(6, new String[]{
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('backup.autoOnExit', 'false')",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('backup.retentionCount', '5')"
        });
        migrations.put(7, new String[]{
            "ALTER TABLE study_sessions ADD COLUMN pomodoro_id INTEGER REFERENCES pomodoro_sessions(id) ON DELETE CASCADE",
            "CREATE INDEX IF NOT EXISTS idx_study_sessions_pomodoro ON study_sessions(pomodoro_id)"
        });
        migrations.put(8, new String[]{
            "ALTER TABLE tasks ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'",
            "ALTER TABLE tasks ADD COLUMN recurrence_interval INTEGER NOT NULL DEFAULT 1",
            "ALTER TABLE tasks ADD COLUMN custom_days TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE tasks ADD COLUMN recurrence_end TEXT"
        });
        migrations.put(9, new String[]{
            "CREATE TABLE IF NOT EXISTS timetables (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, " +
                "start_date TEXT NOT NULL, end_date TEXT NOT NULL, active INTEGER NOT NULL DEFAULT 0, " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_timetables_single_active ON timetables(active) WHERE active = 1",
            "CREATE TABLE IF NOT EXISTS timetable_periods (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "timetable_id INTEGER NOT NULL REFERENCES timetables(id) ON DELETE CASCADE, " +
                "position INTEGER NOT NULL, label TEXT NOT NULL DEFAULT '', " +
                "start_time TEXT NOT NULL, end_time TEXT NOT NULL, " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL, " +
                "UNIQUE(timetable_id, position))",
            "CREATE INDEX IF NOT EXISTS idx_timetable_periods_timetable ON timetable_periods(timetable_id, position)",
            "ALTER TABLE schedules ADD COLUMN timetable_id INTEGER REFERENCES timetables(id) ON DELETE SET NULL",
            "ALTER TABLE schedules ADD COLUMN room TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE schedules ADD COLUMN teacher TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE schedules ADD COLUMN period_start INTEGER",
            "ALTER TABLE schedules ADD COLUMN period_end INTEGER",
            "CREATE INDEX IF NOT EXISTS idx_schedules_timetable_start ON schedules(timetable_id, start_ts)",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_title TEXT",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_description TEXT",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_start_ts TEXT",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_end_ts TEXT",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_room TEXT",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_teacher TEXT",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_color TEXT",
            "ALTER TABLE schedule_exceptions ADD COLUMN override_notes TEXT",
            "ALTER TABLE tasks ADD COLUMN plan_date TEXT",
            "ALTER TABLE tasks ADD COLUMN start_at TEXT",
            "ALTER TABLE tasks ADD COLUMN reminder_lead_minutes INTEGER",
            "ALTER TABLE tasks ADD COLUMN reminder_reference TEXT NOT NULL DEFAULT 'DEADLINE'",
            "CREATE INDEX IF NOT EXISTS idx_tasks_plan_date ON tasks(plan_date, start_at)",
            "CREATE TABLE IF NOT EXISTS notification_jobs (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, entity_type TEXT NOT NULL, " +
                "entity_id INTEGER NOT NULL, occurrence_key TEXT NOT NULL DEFAULT '', fire_at TEXT NOT NULL, " +
                "status TEXT NOT NULL DEFAULT 'PENDING', title TEXT NOT NULL DEFAULT '', " +
                "body TEXT NOT NULL DEFAULT '', dedupe_key TEXT NOT NULL UNIQUE, created_at TEXT NOT NULL, " +
                "sent_at TEXT, snooze_until TEXT)",
            "CREATE INDEX IF NOT EXISTS idx_notification_jobs_due ON notification_jobs(status, fire_at)",
            "CREATE INDEX IF NOT EXISTS idx_notification_jobs_entity ON notification_jobs(entity_type, entity_id)",
            "INSERT OR IGNORE INTO notification_jobs(kind, entity_type, entity_id, occurrence_key, fire_at, " +
                "status, title, body, dedupe_key, created_at, sent_at, snooze_until) " +
                "SELECT 'TASK_DEADLINE', 'TASK', r.task_id, '', r.remind_at, " +
                "CASE r.status WHEN 'SENT' THEN 'SENT' WHEN 'SNOOZED' THEN 'SNOOZED' " +
                "WHEN 'DISMISSED' THEN 'DISMISSED' ELSE 'PENDING' END, " +
                "COALESCE(t.title, ''), '', 'task:' || r.task_id || ':deadline', " +
                "COALESCE(r.created_at, r.remind_at), r.sent_at, " +
                "CASE WHEN r.status = 'SNOOZED' THEN r.remind_at ELSE NULL END " +
                "FROM reminders r LEFT JOIN tasks t ON t.id = r.task_id " +
                "WHERE r.remind_at IS NOT NULL ORDER BY r.id",
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('notifications.graceMinutes', '10')"
        });
        migrations.put(10, new String[]{
            "ALTER TABLE tasks ADD COLUMN estimated_minutes INTEGER",
            "ALTER TABLE tasks ADD COLUMN actual_minutes INTEGER",
            "ALTER TABLE tasks ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE tasks ADD COLUMN parent_task_id INTEGER REFERENCES tasks(id) ON DELETE CASCADE",
            "CREATE INDEX IF NOT EXISTS idx_tasks_parent ON tasks(parent_task_id, sort_order)",
            "CREATE TABLE IF NOT EXISTS task_dependencies (" +
                "task_id INTEGER NOT NULL REFERENCES tasks(id) ON DELETE CASCADE, " +
                "depends_on_task_id INTEGER NOT NULL REFERENCES tasks(id) ON DELETE CASCADE, " +
                "created_at TEXT NOT NULL, " +
                "PRIMARY KEY (task_id, depends_on_task_id), " +
                "CHECK (task_id <> depends_on_task_id))",
            "CREATE INDEX IF NOT EXISTS idx_task_dependencies_depends ON task_dependencies(depends_on_task_id)",
            "ALTER TABLE subjects ADD COLUMN teacher TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE subjects ADD COLUMN icon TEXT NOT NULL DEFAULT 'book'",
            "ALTER TABLE subjects ADD COLUMN objectives TEXT NOT NULL DEFAULT ''",
            "CREATE TABLE IF NOT EXISTS subject_topics (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "subject_id INTEGER NOT NULL REFERENCES subjects(id) ON DELETE CASCADE, " +
                "parent_id INTEGER REFERENCES subject_topics(id) ON DELETE CASCADE, " +
                "name TEXT NOT NULL, notes TEXT NOT NULL DEFAULT '', " +
                "position INTEGER NOT NULL DEFAULT 0, progress INTEGER NOT NULL DEFAULT 0, " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE INDEX IF NOT EXISTS idx_subject_topics_subject ON subject_topics(subject_id, parent_id, position)",
            "ALTER TABLE study_sessions ADD COLUMN goal TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE study_sessions ADD COLUMN rating INTEGER",
            "ALTER TABLE study_sessions ADD COLUMN mood TEXT NOT NULL DEFAULT ''"
        });
        migrations.put(11, new String[]{
            "ALTER TABLE subjects ADD COLUMN target_date TEXT",
            "ALTER TABLE subjects ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'",
            "ALTER TABLE subjects ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0",
            "CREATE INDEX IF NOT EXISTS idx_subjects_status ON subjects(status, sort_order)",
            "ALTER TABLE subject_topics ADD COLUMN kind TEXT NOT NULL DEFAULT 'TOPIC'",
            "ALTER TABLE subject_topics ADD COLUMN description TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE subject_topics ADD COLUMN objectives TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE subject_topics ADD COLUMN status TEXT NOT NULL DEFAULT 'NOT_STARTED'",
            "ALTER TABLE subject_topics ADD COLUMN priority TEXT NOT NULL DEFAULT 'MEDIUM'",
            "ALTER TABLE subject_topics ADD COLUMN estimated_minutes INTEGER",
            "ALTER TABLE subject_topics ADD COLUMN completed_at TEXT",
            "CREATE TABLE IF NOT EXISTS subject_topic_tags (" +
                "topic_id INTEGER NOT NULL REFERENCES subject_topics(id) ON DELETE CASCADE, " +
                "tag_id INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE, " +
                "PRIMARY KEY (topic_id, tag_id))",
            "CREATE INDEX IF NOT EXISTS idx_subject_topic_tags_tag ON subject_topic_tags(tag_id)",
            "ALTER TABLE tasks ADD COLUMN topic_id INTEGER REFERENCES subject_topics(id) ON DELETE SET NULL",
            "ALTER TABLE study_sessions ADD COLUMN topic_id INTEGER REFERENCES subject_topics(id) ON DELETE SET NULL",
            "ALTER TABLE goals ADD COLUMN topic_id INTEGER REFERENCES subject_topics(id) ON DELETE SET NULL",
            "ALTER TABLE documents ADD COLUMN topic_id INTEGER REFERENCES subject_topics(id) ON DELETE SET NULL",
            "CREATE INDEX IF NOT EXISTS idx_tasks_topic ON tasks(topic_id)",
            "CREATE INDEX IF NOT EXISTS idx_study_sessions_topic ON study_sessions(topic_id)",
            "CREATE INDEX IF NOT EXISTS idx_goals_topic ON goals(topic_id)",
            "CREATE INDEX IF NOT EXISTS idx_documents_topic ON documents(topic_id)"
        });
        migrations.put(12, new String[]{
            "ALTER TABLE pomodoro_sessions ADD COLUMN topic_id INTEGER REFERENCES subject_topics(id) ON DELETE SET NULL",
            "CREATE INDEX IF NOT EXISTS idx_pomodoro_topic ON pomodoro_sessions(topic_id)"
        });
        migrations.put(13, new String[]{
            "ALTER TABLE study_sessions ADD COLUMN planned_duration_minutes INTEGER",
            "CREATE TABLE IF NOT EXISTS session_reflections (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "study_session_id INTEGER NOT NULL UNIQUE REFERENCES study_sessions(id) ON DELETE CASCADE, " +
                "studied_content TEXT NOT NULL DEFAULT '', " +
                "accomplishments TEXT NOT NULL DEFAULT '', " +
                "difficulties TEXT NOT NULL DEFAULT '', " +
                "next_steps TEXT NOT NULL DEFAULT '', " +
                "additional_notes TEXT NOT NULL DEFAULT '', " +
                "concentration_rating INTEGER, " +
                "productivity_rating INTEGER, " +
                "difficulty_rating INTEGER, " +
                "objective_completed INTEGER, " +
                "created_at TEXT NOT NULL, " +
                "updated_at TEXT NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_session_reflections_session ON session_reflections(study_session_id)"
        });
        migrations.put(14, new String[]{
            "CREATE TABLE IF NOT EXISTS notes (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "title TEXT NOT NULL DEFAULT '', " +
                "content TEXT NOT NULL DEFAULT '', " +
                "subject_id INTEGER REFERENCES subjects(id) ON DELETE SET NULL, " +
                "pinned INTEGER NOT NULL DEFAULT 0, " +
                "color TEXT NOT NULL DEFAULT '#6366F1', " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE INDEX IF NOT EXISTS idx_notes_subject ON notes(subject_id)",
            "CREATE INDEX IF NOT EXISTS idx_notes_updated ON notes(updated_at)",
            "CREATE TABLE IF NOT EXISTS habits (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', " +
                "color TEXT NOT NULL DEFAULT '#10B981', icon TEXT NOT NULL DEFAULT 'check', " +
                "target_per_week INTEGER NOT NULL DEFAULT 7, archived INTEGER NOT NULL DEFAULT 0, " +
                "created_at TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS habit_logs (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "habit_id INTEGER NOT NULL REFERENCES habits(id) ON DELETE CASCADE, " +
                "log_date TEXT NOT NULL, completed INTEGER NOT NULL DEFAULT 1, " +
                "note TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL, " +
                "UNIQUE(habit_id, log_date))",
            "CREATE INDEX IF NOT EXISTS idx_habit_logs_habit_date ON habit_logs(habit_id, log_date)"
        });
        migrations.put(15, new String[]{
            "ALTER TABLE notes ADD COLUMN parent_note_id INTEGER REFERENCES notes(id) ON DELETE CASCADE",
            "ALTER TABLE notes ADD COLUMN icon TEXT NOT NULL DEFAULT 'file'",
            "CREATE INDEX IF NOT EXISTS idx_notes_parent ON notes(parent_note_id)",
            "CREATE TABLE IF NOT EXISTS note_tags (" +
                "note_id INTEGER NOT NULL REFERENCES notes(id) ON DELETE CASCADE, " +
                "tag_id INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE, " +
                "PRIMARY KEY (note_id, tag_id))",
            "CREATE INDEX IF NOT EXISTS idx_note_tags_tag ON note_tags(tag_id)"
        });
        return migrations;
    }

    public static int latestVersion() {
        int latest = 0;
        for (Integer version : all().keySet()) {
            if (version != null && version.intValue() > latest) {
                latest = version.intValue();
            }
        }
        return latest;
    }
}
