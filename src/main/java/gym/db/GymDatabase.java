package gym.db;

import gym.model.Client;
import gym.model.Entity;
import gym.model.Kind;
import gym.model.Payment;
import gym.model.Snapshot;
import gym.model.Subscription;
import gym.model.Trainer;
import gym.model.Training;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteException;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.sqlite.SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY;

public final class GymDatabase {
    private final Path file;
    private final SQLiteConfig config = new SQLiteConfig();

    public GymDatabase(Path file) {
        this.file = file.toAbsolutePath();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);
    }

    private Connection open() throws SQLException {
        return config.createConnection("jdbc:sqlite:" + file.toUri().toASCIIString());
    }

    public synchronized Path initialize() throws SQLException {
        try (Connection db = open()) {
            return Schema.initialize(db, file);
        }
    }

    public synchronized Snapshot load() throws SQLException {
        try (Connection db = open()) {
            db.setAutoCommit(false);
            Snapshot snapshot = new Snapshot(
                    rows(db, Kind.CLIENT, r -> new Client(r.getLong("id"), r.getString("name"),
                            r.getInt("age"), r.getString("phone"))),
                    rows(db, Kind.TRAINER, r -> new Trainer(r.getLong("id"), r.getString("name"),
                            r.getString("specialization"), money(r, "salary_kopecks"))),
                    rows(db, Kind.SUBSCRIPTION, r -> new Subscription(r.getLong("id"), r.getLong("client_id"),
                            r.getString("type"), money(r, "price_kopecks"), r.getInt("duration_days"),
                            r.getString("start_date") == null ? null : LocalDate.parse(r.getString("start_date")))),
                    rows(db, Kind.TRAINING, r -> new Training(r.getLong("id"), LocalDate.parse(r.getString("date")),
                            r.getObject("start_minute") == null ? null : LocalTime.ofSecondOfDay(r.getInt("start_minute") * 60L),
                            r.getLong("trainer_id"), optionalId(r, "client_id"), r.getInt("duration_minutes"))),
                    rows(db, Kind.PAYMENT, r -> new Payment(r.getLong("id"), r.getLong("client_id"),
                            optionalId(r, "subscription_id"), money(r, "amount_kopecks"), LocalDate.parse(r.getString("date")))));
            db.commit();
            return snapshot;
        }
    }

    private interface Mapper<T> {
        T read(ResultSet row) throws SQLException;
    }

    private static <T> List<T> rows(Connection db, Kind kind, Mapper<T> mapper) throws SQLException {
        List<T> result = new ArrayList<>();
        try (var query = db.createStatement();
             var rows = query.executeQuery("SELECT * FROM " + table(kind) + " ORDER BY id")) {
            while (rows.next()) result.add(mapper.read(rows));
        }
        return result;
    }

    private static Long optionalId(ResultSet row, String column) throws SQLException {
        long id = row.getLong(column);
        return row.wasNull() ? null : id;
    }

    private static BigDecimal money(ResultSet row, String column) throws SQLException {
        return BigDecimal.valueOf(row.getLong(column), 2);
    }

    public synchronized long save(Entity entity) throws SQLException {
        if (entity == null) throw new IllegalArgumentException("Выберите запись для сохранения.");
        entity.validateForSave();
        try (Connection db = open()) {
            return write(db, entity, entity.id() == 0);
        }
    }

    static long write(Connection db, Entity entity, boolean insert) throws SQLException {
        String table = table(entity.kind());
        Fields fields = fields(entity);
        int count = fields.values.length;
        String slots = "?, ".repeat(count - 1) + "?";
        String sql = insert
                ? "INSERT INTO " + table + " (" + fields.columns + ", id) VALUES (" + slots + ", ?)"
                : "UPDATE " + table + " SET (" + fields.columns + ") = (" + slots + ") WHERE id = ?";
        try (var statement = db.prepareStatement(sql + " RETURNING id")) {
            for (int i = 0; i < count; i++) statement.setObject(i + 1, fields.values[i]);
            statement.setObject(count + 1, entity.id() == 0 ? null : entity.id());
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw notFound(entity.id());
                return result.getLong(1);
            }
        } catch (SQLiteException e) {
            String message = switch (e.getResultCode()) {
                case SQLITE_CONSTRAINT_FOREIGNKEY -> switch (entity.kind()) {
                    case PAYMENT -> "Проверьте клиента и абонемент. Абонемент должен принадлежать плательщику.";
                    case SUBSCRIPTION -> "Клиент не найден или у абонемента уже есть оплаты другого клиента.";
                    case TRAINING -> "Тренер или клиент не найден.";
                    default -> throw e;
                };
                case SQLITE_CONSTRAINT_TRIGGER -> {
                    if (!e.getMessage().contains("training_overlap")) throw e;
                    yield "Тренировка пересекается с другой тренировкой тренера или клиента.";
                }
                case SQLITE_CONSTRAINT_CHECK, SQLITE_CONSTRAINT_NOTNULL, SQLITE_CONSTRAINT_DATATYPE ->
                        "Проверьте заполнение полей и допустимые значения.";
                default -> throw e;
            };
            throw new IllegalArgumentException(message, e);
        }
    }

    private record Fields(String columns, Object... values) {}

    private static Fields fields(Entity entity) {
        if (entity instanceof Client v) return new Fields("name, age, phone", v.name(), v.age(), v.phone());
        if (entity instanceof Trainer v) return new Fields("name, specialization, salary_kopecks",
                v.name(), v.specialization(), kopecks(v.salary()));
        if (entity instanceof Subscription v) return new Fields("client_id, type, price_kopecks, duration_days, start_date",
                v.clientId(), v.type(), kopecks(v.price()), v.durationDays(), Objects.toString(v.startDate(), null));
        if (entity instanceof Training v) return new Fields("date, start_minute, trainer_id, client_id, duration_minutes",
                v.date().toString(), v.time() == null ? null : v.time().toSecondOfDay() / 60,
                v.trainerId(), v.clientId(), v.durationMinutes());
        if (entity instanceof Payment v) return new Fields("client_id, subscription_id, amount_kopecks, date",
                v.clientId(), v.subscriptionId(), kopecks(v.amount()), v.date().toString());
        throw new IllegalArgumentException("Неизвестный тип записи.");
    }

    private static long kopecks(BigDecimal value) {
        try {
            return value.movePointRight(2).longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Укажите сумму с точностью до копейки.", e);
        }
    }

    public synchronized void delete(Kind kind, long id) throws SQLException {
        if (id <= 0) throw new IllegalArgumentException("Выберите запись для удаления.");
        String sql = "DELETE FROM " + table(kind) + " WHERE id = ?";
        try (Connection db = open(); var statement = db.prepareStatement(sql)) {
            statement.setLong(1, id);
            if (statement.executeUpdate() == 0) throw notFound(id);
        } catch (SQLiteException e) {
            if (e.getResultCode() != SQLITE_CONSTRAINT_FOREIGNKEY) throw e;
            throw new IllegalArgumentException("Нельзя удалить запись: сначала удалите или измените связанные записи.", e);
        }
    }

    private static IllegalArgumentException notFound(long id) {
        return new IllegalArgumentException("Запись №" + id + " не найдена.");
    }

    private static String table(Kind kind) {
        if (kind == null) throw new IllegalArgumentException("Выберите тип записи.");
        return switch (kind) {
            case CLIENT -> "clients";
            case TRAINER -> "trainers";
            case SUBSCRIPTION -> "subscriptions";
            case TRAINING -> "trainings";
            case PAYMENT -> "payments";
        };
    }
}
