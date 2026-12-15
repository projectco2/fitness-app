package gym.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Payment(long id, long clientId, Long subscriptionId, BigDecimal amount, LocalDate date)
        implements Entity {
    public Payment {
        Checks.id(id);
        Checks.reference(clientId, "клиента");
        if (subscriptionId != null) Checks.reference(subscriptionId, "абонемент");
        amount = Checks.money(amount, false, "Сумма");
        Checks.date(date);
    }

    @Override public Kind kind() { return Kind.PAYMENT; }
}
