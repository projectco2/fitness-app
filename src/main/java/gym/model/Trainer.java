package gym.model;

import java.math.BigDecimal;

public record Trainer(long id, String name, String specialization, BigDecimal salary) implements Entity {
    public Trainer {
        Checks.id(id);
        name = Checks.text(name, "ФИО");
        specialization = Checks.text(specialization, "Специализация");
        salary = Checks.money(salary, true, "Зарплата");
    }

    @Override public Kind kind() { return Kind.TRAINER; }
}
