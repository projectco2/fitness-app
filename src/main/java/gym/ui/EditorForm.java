package gym.ui;

import com.formdev.flatlaf.FlatClientProperties;
import gym.model.*;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Objects;
import java.util.function.Supplier;

import static gym.ui.Theme.*;

final class EditorForm extends JPanel {
    private record Choice(Long id, String label) {
        @Override public String toString() { return label; }
    }

    private final Snapshot data;
    private final Supplier<Entity> build;
    private final long id;

    EditorForm(Kind kind, Entity previous, Snapshot data) {
        super(new GridLayout(0, 1, 0, 12));
        this.data = data;
        id = previous == null ? 0 : previous.id();
        build = switch (kind) {
            case CLIENT -> client((Client) previous);
            case TRAINER -> trainer((Trainer) previous);
            case SUBSCRIPTION -> subscription((Subscription) previous);
            case TRAINING -> training((Training) previous);
            case PAYMENT -> payment((Payment) previous);
        };
    }

    Entity value() {
        Entity result = build.get();
        result.validateForSave();
        return result;
    }

    private Supplier<Entity> client(Client c) {
        var name = text("ФИО", c == null ? "" : c.name(), "Имя и фамилия");
        var age = text("Возраст", c == null ? "" : c.age(), "Полных лет");
        var phone = text("Телефон", c == null ? "" : c.phone(), "+7 (000) 000-00-00");
        return () -> new Client(id, name.getText(), number(age, "Возраст"), phone.getText());
    }

    private Supplier<Entity> trainer(Trainer t) {
        var name = text("ФИО", t == null ? "" : t.name(), "Имя и фамилия");
        var specialty = text("Специализация", t == null ? "" : t.specialization(), "Например, пилатес");
        var salary = text("Зарплата, ₽", t == null ? "" : t.salary(), "0,00");
        return () -> new Trainer(id, name.getText(), specialty.getText(), amount(salary));
    }

    private Supplier<Entity> subscription(Subscription s) {
        var client = clients(s == null ? null : s.clientId(), false);
        var tariff = text("Тариф", s == null ? "" : s.type(), "Например, безлимит");
        var price = text("Цена, ₽", s == null ? "" : s.price(), "0,00");
        var date = field("Дата начала", new DateField(s == null ? LocalDate.now() : s.startDate()));
        var duration = text("Срок, дней", s == null ? 30 : s.durationDays(), "30");
        return () -> new Subscription(id, required(client, "клиента"), tariff.getText(), amount(price),
                number(duration, "Срок"), date.value());
    }

    private Supplier<Entity> training(Training t) {
        var trainer = choices("Тренер", "Выберите тренера");
        for (Trainer coach : data.trainers()) {
            option(trainer, coach.id(), coach.name(), t == null ? null : t.trainerId());
        }
        var client = clients(t == null ? null : t.clientId(), true);
        var date = field("Дата", new DateField(t == null ? LocalDate.now() : t.date()));
        var time = text("Начало, ЧЧ:ММ", t == null || t.time() == null ? "" : t.time(), "09:30");
        var duration = text("Длительность, мин", t == null ? 60 : t.durationMinutes(), "60");
        return () -> new Training(id, date.value(), time(time), required(trainer, "тренера"),
                selected(client), number(duration, "Длительность"));
    }

    private Supplier<Entity> payment(Payment payment) {
        var client = clients(payment == null ? null : payment.clientId(), false);
        var pass = choices("Абонемент", "Без привязки");
        Runnable update = () -> {
            pass.removeAllItems();
            pass.addItem(new Choice(null, "Без привязки"));
            for (Subscription s : data.subscriptions()) {
                if (Objects.equals(s.clientId(), selected(client))) {
                    option(pass, s.id(), s.type() + " · " + ClubData.format(s.price()),
                            payment == null ? null : payment.subscriptionId());
                }
            }
            pass.setEnabled(pass.getItemCount() > 1);
        };
        update.run();
        client.addActionListener(event -> update.run());
        var sum = text("Сумма, ₽", payment == null ? "" : payment.amount(), "0,00");
        var date = field("Дата оплаты", new DateField(payment == null ? LocalDate.now() : payment.date()));
        return () -> new Payment(id, required(client, "клиента"), selected(pass), amount(sum), date.value());
    }

    private <T extends JComponent> T field(String title, T control) {
        var row = panel(new BorderLayout(0, 4));
        JLabel name = label(title, 13, MUTED, true);
        name.setLabelFor(control);
        row.add(name, BorderLayout.NORTH);
        row.add(control);
        add(row);
        return control;
    }

    private JTextField text(String title, Object initial, String hint) {
        String value = initial instanceof BigDecimal d ? d.toPlainString().replace('.', ',') : initial.toString();
        var text = new JTextField(value);
        text.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, hint);
        return field(title, text);
    }

    private JComboBox<Choice> choices(String title, String hint) {
        var box = new JComboBox<Choice>();
        box.addItem(new Choice(null, hint));
        return field(title, box);
    }

    private JComboBox<Choice> clients(Long id, boolean optional) {
        var box = choices("Клиент", optional ? "Без клиента" : "Выберите клиента");
        for (Client c : data.clients()) option(box, c.id(), c.name(), id);
        return box;
    }

    private void option(JComboBox<Choice> box, long id, String label, Long selectedId) {
        var choice = new Choice(id, "№" + id + "  ·  " + label);
        box.addItem(choice);
        if (Objects.equals(id, selectedId)) box.setSelectedItem(choice);
    }

    private Long selected(JComboBox<Choice> box) {
        return ((Choice) box.getSelectedItem()).id();
    }

    private long required(JComboBox<Choice> box, String label) {
        Long id = selected(box);
        if (id == null) throw new IllegalArgumentException("Выберите " + label + " из списка.");
        return id;
    }

    private int number(JTextField field, String label) {
        try {
            return Integer.parseInt(field.getText().strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + ": введите целое число.");
        }
    }

    private BigDecimal amount(JTextField field) {
        String raw = field.getText().strip().replace(',', '.');
        if (!raw.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException("Введите сумму в рублях, например 3200 или 1990,50.");
        }
        return new BigDecimal(raw);
    }

    private LocalTime time(JTextField field) {
        try {
            return LocalTime.parse(field.getText().strip(), DateTimeFormatter.ofPattern("HH:mm")
                    .withResolverStyle(ResolverStyle.STRICT));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Укажите время в формате ЧЧ:ММ, например 09:30.");
        }
    }
}
