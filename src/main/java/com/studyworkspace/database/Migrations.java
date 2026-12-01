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
        return migrations;
    }
}
