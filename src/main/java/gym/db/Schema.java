package gym.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Schema {
    private static final int VERSION = 1;
    private static final List<String> DDL = List.of(
            """
            CREATE TABLE clients (
                id INTEGER PRIMARY KEY AUTOINCREMENT CHECK (id > 0),
                name TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 100 AND trim(name) <> ''),
                age INTEGER NOT NULL CHECK (age BETWEEN 1 AND 120),
                phone TEXT NOT NULL CHECK (length(phone) <= 100 AND phone NOT GLOB '*[^0-9 ()+-]*'
                    AND length(replace(replace(replace(replace(replace(phone,
                        ' ', ''), '(', ''), ')', ''), '+', ''), '-', '')) BETWEEN 7 AND 15)
            ) STRICT""",
            """
            CREATE TABLE trainers (
                id INTEGER PRIMARY KEY AUTOINCREMENT CHECK (id > 0),
                name TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 100 AND trim(name) <> ''),
                specialization TEXT NOT NULL CHECK (length(specialization) BETWEEN 1 AND 100 AND trim(specialization) <> ''),
                salary_kopecks INTEGER NOT NULL CHECK (salary_kopecks BETWEEN 0 AND 99999999999)
            ) STRICT""",
            """
            CREATE TABLE subscriptions (
                id INTEGER PRIMARY KEY AUTOINCREMENT CHECK (id > 0),
                client_id INTEGER NOT NULL REFERENCES clients(id),
                type TEXT NOT NULL CHECK (length(type) BETWEEN 1 AND 100 AND trim(type) <> ''),
                price_kopecks INTEGER NOT NULL CHECK (price_kopecks BETWEEN 1 AND 99999999999),
                duration_days INTEGER NOT NULL CHECK (duration_days BETWEEN 1 AND 3650),
                start_date TEXT CHECK (date(start_date) IS start_date),
                UNIQUE (id, client_id)
            ) STRICT""",
            """
            CREATE TABLE trainings (
                id INTEGER PRIMARY KEY AUTOINCREMENT CHECK (id > 0),
                date TEXT NOT NULL CHECK (date(date) IS date),
                start_minute INTEGER CHECK (start_minute BETWEEN 0 AND 1439),
                trainer_id INTEGER NOT NULL REFERENCES trainers(id),
                client_id INTEGER REFERENCES clients(id),
                duration_minutes INTEGER NOT NULL CHECK (duration_minutes BETWEEN 1 AND 720),
                CHECK (start_minute + duration_minutes <= 1440)
            ) STRICT""",
            """
            CREATE TABLE payments (
                id INTEGER PRIMARY KEY AUTOINCREMENT CHECK (id > 0),
                client_id INTEGER NOT NULL REFERENCES clients(id),
                subscription_id INTEGER,
                amount_kopecks INTEGER NOT NULL CHECK (amount_kopecks BETWEEN 1 AND 99999999999),
                date TEXT NOT NULL CHECK (date(date) IS date),
                FOREIGN KEY (subscription_id, client_id) REFERENCES subscriptions(id, client_id)
            ) STRICT""",
            "CREATE INDEX trainings_by_date ON trainings(date)",
            overlapTrigger("INSERT"), overlapTrigger("UPDATE"));

    private Schema() {}

    private static String overlapTrigger(String operation) {
        return """
                CREATE TRIGGER check_training_%s AFTER %s ON trainings
                WHEN EXISTS (
                    SELECT 1 FROM trainings
                    WHERE date = NEW.date AND id <> NEW.id
                      AND (trainer_id = NEW.trainer_id OR client_id = NEW.client_id)
                      AND start_minute < NEW.start_minute + NEW.duration_minutes
                      AND NEW.start_minute < start_minute + duration_minutes
                )
                BEGIN SELECT RAISE(ABORT, 'training_overlap'); END""".formatted(operation, operation);
    }

    static Path initialize(Connection db, Path file) throws SQLException {
        try (Statement sql = db.createStatement()) {
            Set<String> definitions = new HashSet<>();
            try (var rows = sql.executeQuery("SELECT sql FROM sqlite_schema WHERE name NOT GLOB 'sqlite_*'")) {
                while (rows.next()) definitions.add(rows.getString(1));
            }
            int version;
            try (var row = sql.executeQuery("PRAGMA user_version")) {
                row.next();
                version = row.getInt(1);
            }
            if (version == VERSION && definitions.equals(Set.copyOf(DDL))) return null;
            if (version != 0 || !definitions.isEmpty() && !LegacySchema.matches(definitions)) {
                throw new SQLException("Неизвестная схема базы данных. Файл не изменён: " + file);
            }

            Path backup = definitions.isEmpty() ? null : backup(db, file);
            db.setAutoCommit(false);
            try {
                if (backup != null) LegacySchema.renameTables(sql);
                for (String ddl : DDL) sql.execute(ddl);
                if (backup != null) LegacySchema.transfer(db, sql);
                sql.execute("PRAGMA user_version = " + VERSION);
                db.commit();
                return backup;
            } catch (SQLException | RuntimeException e) {
                try {
                    db.rollback();
                } catch (SQLException rollback) {
                    e.addSuppressed(rollback);
                }
                if (backup == null) throw e;
                throw new SQLException("Ошибка переноса данных. Резервная копия: " + backup + ". " + e.getMessage(), e);
            }
        }
    }

    private static Path backup(Connection db, Path file) throws SQLException {
        Path copy;
        try {
            copy = Files.createTempFile(file.getParent(), file.getFileName() + ".", ".bak");
        } catch (IOException e) {
            throw new SQLException("Не удалось создать резервную копию рядом с " + file, e);
        }
        // В отличие от копирования файла, VACUUM INTO включает подтверждённые записи из WAL.
        try (var statement = db.prepareStatement("VACUUM INTO ?")) {
            statement.setString(1, copy.toString());
            statement.execute();
            return copy;
        } catch (SQLException e) {
            try {
                Files.deleteIfExists(copy);
            } catch (IOException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw new SQLException("Не удалось создать резервную копию: " + copy, e);
        }
    }
}
