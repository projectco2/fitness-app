package gym.db;

import gym.model.Client;
import gym.model.Entity;
import gym.model.Payment;
import gym.model.Subscription;
import gym.model.Trainer;
import gym.model.Training;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class LegacySchema {
    private static final DateTimeFormatter RUSSIAN_DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final List<String> TABLES = List.of("clients", "trainers", "subscriptions", "trainings", "payments");
    private static final Set<String> DDL = Set.of(
            "CREATE TABLE clients (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, age INTEGER, phone TEXT)",
            "CREATE TABLE trainers (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, specialization TEXT, salary REAL)",
            "CREATE TABLE subscriptions (id INTEGER PRIMARY KEY AUTOINCREMENT, client_id INTEGER, type TEXT NOT NULL, "
                    + "price REAL, duration_days INTEGER, FOREIGN KEY (client_id) REFERENCES clients(id))",
            "CREATE TABLE trainings (id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT, trainer_id INTEGER, "
                    + "duration INTEGER, FOREIGN KEY (trainer_id) REFERENCES trainers(id))",
            "CREATE TABLE payments (id INTEGER PRIMARY KEY AUTOINCREMENT, client_id INTEGER, amount REAL, "
                    + "date TEXT, FOREIGN KEY (client_id) REFERENCES clients(id))");

    private LegacySchema() {}

    static boolean matches(Set<String> definitions) {
        // У исходного DatabaseHelper нет ни индексов, ни триггеров, ни строковых литералов в DDL.
        return normalized(definitions).equals(normalized(DDL));
    }

    private static Set<String> normalized(Set<String> definitions) {
        return definitions.stream().map(s -> s.toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ").replaceAll("\\s*([(),])\\s*", "$1")).collect(Collectors.toSet());
    }

    static void renameTables(Statement sql) throws SQLException {
        for (String table : TABLES) sql.execute("ALTER TABLE " + table + " RENAME TO old_" + table);
    }

    static void transfer(Connection db, Statement sql) throws SQLException {
        // AUTOINCREMENT должен помнить и ранее удалённые номера, даже если таблица уже пуста.
        sql.executeUpdate("INSERT INTO sqlite_sequence(name, seq) "
                + "SELECT substr(name, 5), seq FROM sqlite_sequence WHERE name GLOB 'old_*'");
        copy(db, "clients", (r, id) -> new Client(id, text(r, "name"), integer(r, "age"), text(r, "phone")));
        copy(db, "trainers", (r, id) -> new Trainer(id, text(r, "name"), text(r, "specialization"), money(r, "salary")));
        copy(db, "subscriptions", (r, id) -> new Subscription(id, reference(r, "client_id"), text(r, "type"),
                money(r, "price"), integer(r, "duration_days"), null));
        copy(db, "trainings", (r, id) -> new Training(id, date(r), null, reference(r, "trainer_id"),
                null, integer(r, "duration")));
        copy(db, "payments", (r, id) -> new Payment(id, reference(r, "client_id"), null, money(r, "amount"), date(r)));
        for (int i = TABLES.size() - 1; i >= 0; i--) sql.execute("DROP TABLE old_" + TABLES.get(i));
    }

    private interface Converter {
        Entity convert(ResultSet row, long id) throws SQLException;
    }

    private static void copy(Connection db, String table, Converter converter) throws SQLException {
        try (var query = db.createStatement(); var rows = query.executeQuery("SELECT * FROM old_" + table + " ORDER BY id")) {
            while (rows.next()) {
                long id = rows.getLong("id");
                try {
                    if (id <= 0) throw new IllegalArgumentException("Номер записи должен быть положительным.");
                    // У старых записей неизвестны дата начала, время и новые связи.
                    GymDatabase.write(db, converter.convert(rows, id), true);
                } catch (SQLException | IllegalArgumentException e) {
                    throw new SQLException("Таблица " + table + ", ID " + id + ": " + e.getMessage(), e);
                }
            }
        }
    }

    private static String text(ResultSet row, String column) throws SQLException {
        if (row.getObject(column) instanceof String value) return value;
        throw new IllegalArgumentException("В поле " + column + " ожидается текст.");
    }

    private static int integer(ResultSet row, String column) throws SQLException {
        // getInt преобразует нечисловой текст в ноль и отбрасывает дробную часть.
        if (row.getObject(column) instanceof Integer value) return value;
        throw new IllegalArgumentException("В поле " + column + " ожидается целое число в допустимом диапазоне.");
    }

    private static long reference(ResultSet row, String column) throws SQLException {
        Object value = row.getObject(column);
        if (value instanceof Integer || value instanceof Long) return ((Number) value).longValue();
        throw new IllegalArgumentException("В поле " + column + " ожидается номер связанной записи.");
    }

    private static BigDecimal money(ResultSet row, String column) throws SQLException {
        Object value = row.getObject(column);
        if (value instanceof Number n && Double.isFinite(n.doubleValue())) {
            try {
                return new BigDecimal(n.toString()).setScale(2, RoundingMode.UNNECESSARY);
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("Сумма в поле " + column + " содержит доли копейки.", e);
            }
        }
        throw new IllegalArgumentException("В поле " + column + " ожидается сумма.");
    }

    private static LocalDate date(ResultSet row) throws SQLException {
        String value = text(row, "date");
        try {
            return LocalDate.parse(value, value.contains(".") ? RUSSIAN_DATE : DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Некорректная дата. Ожидается гггг-мм-дд или дд.мм.гггг.", e);
        }
    }
}
