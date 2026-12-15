package gym.db;

import gym.model.Client;
import gym.model.Payment;
import gym.model.Snapshot;
import gym.model.Subscription;
import gym.model.Trainer;
import gym.model.Training;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MigrationTest {
    private static final long CLIENT = 4_294_967_301L;
    private static final LocalDate DATE = LocalDate.of(2024, 2, 29);

    @TempDir Path directory;
    private Path file;
    private GymDatabase db;

    @BeforeEach
    void createOriginalDatabase() throws SQLException {
        file = directory.resolve("Старый клуб 'А'.db");
        db = new GymDatabase(file);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file); var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE IF NOT EXISTS clients (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "name TEXT NOT NULL, age INTEGER, phone TEXT)");
            sql.execute("CREATE TABLE IF NOT EXISTS trainers (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "name TEXT NOT NULL, specialization TEXT, salary REAL)");
            sql.execute("CREATE TABLE IF NOT EXISTS subscriptions (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "client_id INTEGER, type TEXT NOT NULL, price REAL, duration_days INTEGER, "
                    + "FOREIGN KEY (client_id) REFERENCES clients(id))");
            sql.execute("CREATE TABLE IF NOT EXISTS trainings (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "date TEXT, trainer_id INTEGER, duration INTEGER, FOREIGN KEY (trainer_id) REFERENCES trainers(id))");
            sql.execute("CREATE TABLE IF NOT EXISTS payments (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "client_id INTEGER, amount REAL, date TEXT, FOREIGN KEY (client_id) REFERENCES clients(id))");
            sql.executeUpdate("INSERT INTO clients VALUES (4294967301, 'Нина', 27, '89990000000')");
            sql.executeUpdate("INSERT INTO clients VALUES (4294967310, 'Лев', 32, '89990000001')");
            sql.executeUpdate("DELETE FROM clients WHERE id = 4294967310");
            sql.executeUpdate("INSERT INTO trainers VALUES (21, 'Егор', 'Бокс', 45678.09)");
            sql.executeUpdate("INSERT INTO subscriptions VALUES (31, 4294967301, 'Зал', 1200.01, 30)");
            sql.executeUpdate("INSERT INTO trainings VALUES (41, '29.02.2024', 21, 60)");
            sql.executeUpdate("INSERT INTO payments VALUES (51, 4294967301, 1200.01, '2024-02-29')");
        }
    }

    @Test
    void backsUpCommittedWalAndPreservesIdsLinksMoneyAndUnknownFields() throws Exception {
        Path backup;
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file); var sql = connection.createStatement()) {
            sql.execute("PRAGMA journal_mode = WAL");
            sql.executeUpdate("UPDATE payments SET amount = 0.29");
            backup = db.initialize();
        }
        assertNotNull(backup);
        assertEquals(directory, backup.getParent());
        assertEquals(List.of(backup), backups());
        assertEquals("0.29", scalar(backup, "SELECT amount FROM payments"));
        assertEquals("29.02.2024", scalar(backup, "SELECT date FROM trainings"));
        assertEquals("0", scalar(backup, "PRAGMA user_version"));
        Subscription subscription = new Subscription(31, CLIENT, "Зал", new BigDecimal("1200.01"), 30, null);
        Training training = new Training(41, DATE, null, 21, null, 60);
        Snapshot expected = new Snapshot(
                List.of(new Client(CLIENT, "Нина", 27, "89990000000")),
                List.of(new Trainer(21, "Егор", "Бокс", new BigDecimal("45678.09"))),
                List.of(subscription), List.of(training),
                List.of(new Payment(51, CLIENT, null, new BigDecimal("0.29"), DATE)));
        assertEquals(expected, db.load());
        assertNull(new GymDatabase(file).initialize());
        assertEquals(List.of(backup), backups());
        assertThrows(IllegalArgumentException.class, () -> db.save(subscription));
        assertThrows(IllegalArgumentException.class, () -> db.save(training));
        assertEquals(4_294_967_311L, db.save(new Client(0, "Аня", 18, "89990000002")));
        db.save(new Training(0, DATE, LocalTime.NOON, 21, CLIENT, 30));
        db.save(new Training(41, DATE, LocalTime.of(13, 0), 21, null, 60));
        db.save(new Subscription(31, CLIENT, "Зал", subscription.price(), 30, DATE));
        assertEquals("1", scalar(backup, "SELECT count(*) FROM clients"));
    }

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", textBlock = """
            clients,       age,            4294967301, abc
            clients,       age,            4294967301, 4294967323
            clients,       phone,          4294967301, 123
            trainers,      salary,         21,         not-a-number
            trainers,      specialization, 21,         NULL
            subscriptions, duration_days,  31,         3.5
            subscriptions, client_id,      31,         NULL
            trainings,     date,           41,         29.02.2023
            trainings,     trainer_id,     41,         999
            trainings,     duration,       41,         -10
            payments,      date,           51,         2024-02-30
            payments,      amount,         51,         0.001
            payments,      client_id,      51,         999
            """)
    void badRowRollsBackSchemaAndDataWithoutChangingTheBackup(String table, String column, long id, String value)
            throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var update = connection.prepareStatement("UPDATE " + table + " SET " + column + " = ?")) {
            update.setString(1, value);
            update.executeUpdate();
        }
        String query = "SELECT quote(" + column + ") FROM " + table;
        String original = scalar(file, query);
        SQLException error = assertThrows(SQLException.class, db::initialize);
        assertTrue(error.getMessage().contains(table), error.getMessage());
        assertTrue(error.getMessage().contains("ID " + id), error.getMessage());
        assertEquals(1, backups().size());
        Path backup = backups().get(0);
        assertTrue(error.getMessage().contains(backup.toString()));
        for (Path path : List.of(file, backup)) {
            assertEquals(original, scalar(path, query));
            assertEquals("0", scalar(path, "PRAGMA user_version"));
            assertEquals("1200.01", scalar(path, "SELECT price FROM subscriptions"));
            assertEquals("0", scalar(path, "SELECT count(*) FROM sqlite_schema WHERE name GLOB 'old_*'"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"PRAGMA user_version = 99", "ALTER TABLE clients ADD COLUMN email TEXT",
            "CREATE TABLE notes (id INTEGER)", "DROP TABLE payments", "CREATE INDEX by_age ON clients(age)"})
    void refusesUnrecognizedSchemasWithoutStartingMigration(String change) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file); var sql = connection.createStatement()) {
            sql.execute(change);
        }
        byte[] before = Files.readAllBytes(file);
        SQLException error = assertThrows(SQLException.class, db::initialize);
        assertTrue(error.getMessage().contains("Неизвестная схема"));
        assertArrayEquals(before, Files.readAllBytes(file));
        assertTrue(backups().isEmpty());
    }

    private List<Path> backups() throws IOException {
        try (var files = Files.list(directory)) {
            return files.filter(path -> path.toString().endsWith(".bak")).toList();
        }
    }

    private static String scalar(Path path, String query) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + path);
             var sql = connection.createStatement(); var row = sql.executeQuery(query)) {
            assertTrue(row.next());
            return row.getString(1);
        }
    }
}
