package gym.db;

import gym.model.Client;
import gym.model.Kind;
import gym.model.Payment;
import gym.model.Snapshot;
import gym.model.Subscription;
import gym.model.Trainer;
import gym.model.Training;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GymDatabaseTest {
    private static final LocalDate DATE = LocalDate.of(2026, 3, 10);
    private static final BigDecimal PRICE = new BigDecimal("999999999.99");
    private static final String PHONE = "+7 (900) 123-45-67";

    @TempDir Path directory;
    private Path file;
    private GymDatabase db;

    @BeforeEach
    void initialize() throws SQLException {
        file = directory.resolve("Клуб O'Брайен.db");
        db = new GymDatabase(file);
        assertNull(db.initialize());
    }

    @Test
    void insertsUpdatesAndDeletesAllFiveKinds() throws SQLException {
        long client = client("Иван");
        long trainer = trainer("Пётр");
        long subscription = db.save(new Subscription(0, client, "Зал", PRICE, 30, DATE));
        long training = db.save(new Training(0, DATE, LocalTime.NOON, trainer, null, 60));
        long payment = db.save(new Payment(0, client, null, new BigDecimal("0.01"), DATE));
        assertTrue(client > 0 && trainer > 0 && subscription > 0 && training > 0 && payment > 0);
        Snapshot inserted = db.load();
        assertNull(inserted.trainings().get(0).clientId());
        assertNull(inserted.payments().get(0).subscriptionId());
        assertEquals(new BigDecimal("0.01"), inserted.payments().get(0).amount());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var sql = connection.createStatement();
             var row = sql.executeQuery("SELECT typeof(price_kopecks), price_kopecks FROM subscriptions")) {
            assertTrue(row.next());
            assertEquals("integer", row.getString(1));
            assertEquals(99_999_999_999L, row.getLong(2));
        }

        Client c = new Client(client, "Иван О'Брайен; |", 41, PHONE);
        Trainer t = new Trainer(trainer, "Пётр", "Йога", new BigDecimal("59876.03"));
        Subscription s = new Subscription(subscription, client, "Йога", PRICE, 3650, DATE.plusDays(1));
        Training session = new Training(training, DATE.plusDays(2), LocalTime.of(9, 7), trainer, client, 45);
        Payment p = new Payment(payment, client, subscription, new BigDecimal("222.29"), DATE.plusDays(1));
        assertEquals(client, db.save(c));
        assertEquals(trainer, db.save(t));
        assertEquals(subscription, db.save(s));
        assertEquals(training, db.save(session));
        assertEquals(payment, db.save(p));

        db = new GymDatabase(file);
        assertNull(db.initialize());
        assertEquals(new Snapshot(List.of(c), List.of(t), List.of(s), List.of(session), List.of(p)), db.load());
        db.delete(Kind.PAYMENT, payment);
        db.delete(Kind.SUBSCRIPTION, subscription);
        db.delete(Kind.TRAINING, training);
        db.delete(Kind.CLIENT, client);
        db.delete(Kind.TRAINER, trainer);
        assertEquals(new Snapshot(List.of(), List.of(), List.of(), List.of(), List.of()), db.load());
    }

    @Test
    void rejectsMissingParentsAndBrokenPaymentOwnershipInBothDirections() throws SQLException {
        long owner = client("Вера");
        long other = client("Тамара");
        long trainer = trainer("Денис");
        long subscription = db.save(new Subscription(0, owner, "Бассейн", PRICE, 10, DATE));
        long payment = db.save(new Payment(0, owner, subscription, PRICE, DATE));
        long training = db.save(new Training(0, DATE, LocalTime.NOON, trainer, other, 30));
        Snapshot before = db.load();

        refused(() -> db.save(new Subscription(0, 999, "Зал", PRICE, 10, DATE)));
        refused(() -> db.save(new Payment(0, 999, null, PRICE, DATE)));
        refused(() -> db.save(new Training(0, DATE, LocalTime.NOON, 999, null, 30)));
        refused(() -> db.save(new Training(training, DATE, LocalTime.NOON, trainer, 999L, 30)));
        refused(() -> db.save(new Payment(0, owner, 999L, PRICE, DATE)));
        refused(() -> db.save(new Payment(0, other, subscription, PRICE, DATE)));
        refused(() -> db.save(new Payment(payment, other, subscription, PRICE, DATE)));
        refused(() -> db.save(new Subscription(subscription, other, "Зал", PRICE, 10, DATE)));
        refused(() -> db.delete(Kind.CLIENT, owner));
        refused(() -> db.delete(Kind.CLIENT, other));
        refused(() -> db.delete(Kind.TRAINER, trainer));
        refused(() -> db.delete(Kind.SUBSCRIPTION, subscription));
        assertEquals(before, db.load());

        db.save(new Payment(payment, owner, null, PRICE, DATE));
        db.save(new Subscription(subscription, other, "Зал", PRICE, 10, DATE));
        refused(() -> db.delete(Kind.CLIENT, owner));
        db.delete(Kind.PAYMENT, payment);
        db.delete(Kind.CLIENT, owner);
    }

    @Test
    void checksIntervalsByTrainerOrClientButAllowsAdjacentSlotsAndSelfUpdate() throws SQLException {
        long first = trainer("Илья");
        long second = trainer("Нина");
        long client = client("Алла");
        LocalTime ten = LocalTime.of(10, 0);
        long id = db.save(new Training(0, DATE, ten, first, client, 60));
        db.save(new Training(id, DATE, ten, first, client, 60));
        db.save(new Training(0, DATE, ten.minusMinutes(30), first, null, 30));
        long next = db.save(new Training(0, DATE, ten.plusHours(1), second, client, 40));
        db.save(new Training(0, DATE, ten.minusMinutes(30), second, null, 30));
        db.save(new Training(0, DATE.plusDays(1), ten, first, client, 60));
        Snapshot before = db.load();

        refused(() -> db.save(new Training(0, DATE, ten.plusMinutes(59), first, null, 30)));
        refused(() -> db.save(new Training(0, DATE, ten.plusMinutes(5), second, client, 10)));
        refused(() -> db.save(new Training(0, DATE, ten.minusHours(1), first, null, 180)));
        refused(() -> db.save(new Training(next, DATE, ten.plusMinutes(59), second, client, 40)));
        assertEquals(before, db.load());
    }

    @Test
    void missingRecordsAreNotInsertedAndSqlFailuresAreNotUserErrors() throws SQLException {
        refused(() -> db.save(new Client(22, "Иван", 23, PHONE)));
        refused(() -> db.delete(Kind.CLIENT, 22));
        refused(() -> db.delete(Kind.CLIENT, 0));
        assertTrue(db.load().clients().isEmpty());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file); var sql = connection.createStatement()) {
            sql.execute("DROP TABLE clients");
        }
        assertThrows(SQLException.class, db::load);
        assertThrows(SQLException.class, () -> client("Иван"));
        assertThrows(SQLException.class, () -> db.delete(Kind.CLIENT, 1));
    }

    @Test
    void sqliteAlsoEnforcesTypesRangesAndCalendarDates() throws SQLException {
        long trainer = trainer("Лена");
        long client = client("Борис");
        db.save(new Payment(0, client, null, PRICE, DATE));
        db.save(new Training(0, DATE, LocalTime.of(23, 30), trainer, null, 20));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file); var sql = connection.createStatement()) {
            assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE clients SET age = 121"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE clients SET phone = '123'"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE clients SET name = NULL"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE trainers SET salary_kopecks = 0.1"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE payments SET amount_kopecks = 0"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE payments SET date = '2025-02-29'"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE trainings SET duration_minutes = 31"));
        }
    }

    private long client(String name) throws SQLException {
        return db.save(new Client(0, name, 25, PHONE));
    }

    private long trainer(String name) throws SQLException {
        return db.save(new Trainer(0, name, "Плавание", BigDecimal.ZERO));
    }

    private static void refused(Executable operation) {
        var error = assertThrows(IllegalArgumentException.class, operation);
        assertTrue(error.getMessage().matches(".*[а-яА-ЯёЁ].*"), error.getMessage());
    }
}
