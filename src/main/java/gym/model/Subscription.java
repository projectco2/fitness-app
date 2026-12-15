package gym.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Subscription(long id, long clientId, String type, BigDecimal price, int durationDays,
                           LocalDate startDate) implements Entity {
    public Subscription {
        Checks.id(id);
        Checks.reference(clientId, "клиента");
        type = Checks.text(type, "Тариф");
        price = Checks.money(price, false, "Цена");
        Checks.range(durationDays, 1, 3650, "Срок в днях");
        if (startDate != null) Checks.date(startDate);
    }

    @Override public Kind kind() { return Kind.SUBSCRIPTION; }

    @Override public void validateForSave() {
        Checks.date(startDate);
    }

    public LocalDate endDate() {
        return startDate == null ? null : startDate.plusDays(durationDays - 1L);
    }

    public boolean activeOn(LocalDate day) {
        return startDate != null && !day.isBefore(startDate) && !day.isAfter(endDate());
    }
}
