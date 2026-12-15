package gym.ui;

import gym.model.Client;
import gym.model.Entity;
import gym.model.Snapshot;
import gym.model.Subscription;
import gym.model.Trainer;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

final class ClubData {
    static final Locale RU = Locale.forLanguageTag("ru-RU");
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
    final Snapshot snapshot;
    final LocalDate today;
    private final Map<Long, String> clients;
    private final Map<Long, String> trainers;
    private final Map<Long, String> subscriptions;

    ClubData(Snapshot snapshot, LocalDate today) {
        this.snapshot = snapshot;
        this.today = today;
        clients = index(snapshot.clients(), Client::name);
        trainers = index(snapshot.trainers(), Trainer::name);
        subscriptions = index(snapshot.subscriptions(), s -> s.type() + " · №" + s.id());
    }

    private static <T extends Entity> Map<Long, String> index(List<T> rows, Function<T, String> label) {
        return rows.stream().collect(Collectors.toMap(Entity::id, label));
    }

    String client(Long id) { return id == null ? "Без клиента" : clients.getOrDefault(id, "№" + id); }
    String trainer(long id) { return trainers.getOrDefault(id, "№" + id); }
    String subscription(Long id) { return id == null ? "Без привязки" : subscriptions.getOrDefault(id, "№" + id); }

    String status(Subscription pass) {
        if (pass.startDate() == null) return "Нет даты";
        if (pass.startDate().isAfter(today)) return "Запланирован";
        return pass.activeOn(today) ? "Активен" : "Истёк";
    }

    static String format(Object value) {
        if (value == null) return "—";
        if (value instanceof LocalDate day) return DATE.format(day);
        if (value instanceof BigDecimal amount) {
            var format = NumberFormat.getNumberInstance(RU);
            format.setMinimumFractionDigits(amount.stripTrailingZeros().scale() > 0 ? 2 : 0);
            return format.format(amount) + " ₽";
        }
        return value.toString();
    }
}
