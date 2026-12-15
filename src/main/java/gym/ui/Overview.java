package gym.ui;

import gym.model.Payment;
import gym.model.Subscription;
import gym.model.Training;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.function.Consumer;

import static gym.ui.Theme.*;

final class Overview extends JPanel {
    Overview(ClubData data, Consumer<Section> open) {
        super(new BorderLayout(0, 18));
        setOpaque(false);
        var snapshot = data.snapshot;
        var today = data.today;
        var month = YearMonth.from(today);
        var active = snapshot.subscriptions().stream().filter(s -> s.activeOn(today)).toList();
        var income = snapshot.payments().stream().filter(p -> YearMonth.from(p.date()).equals(month))
                .map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        var metrics = panel(new GridLayout(1, 3, 16, 0));
        metrics.add(metric("Клиентов в клубе", String.valueOf(snapshot.clients().size()), Symbol.CLIENTS, true));
        metrics.add(metric("Активных абонементов", String.valueOf(active.size()), Symbol.SUBSCRIPTIONS, false));
        metrics.add(metric("Оплаты за месяц", ClubData.format(income), Symbol.PAYMENTS, false));
        add(metrics, BorderLayout.NORTH);

        JPanel lists = panel(new GridLayout(1, 2, 16, 0));
        JPanel sessions = rows();
        snapshot.trainings().stream().filter(t -> t.date().equals(today))
                .sorted(Comparator.comparing(Training::time, Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(t -> sessions.add(line(ClubData.format(t.time()), data.client(t.clientId()),
                        data.trainer(t.trainerId()) + "  ·  " + t.durationMinutes() + " мин", MINT)));
        lists.add(list("Тренировки сегодня", sessions, "На сегодня тренировок нет", "К расписанию",
                () -> open.accept(Section.TRAININGS)));

        JPanel passes = rows();
        active.stream().filter(s -> s.endDate().isBefore(today.plusDays(7)))
                .sorted(Comparator.comparing(Subscription::endDate)).forEach(s -> {
                    long left = ChronoUnit.DAYS.between(today, s.endDate());
                    String deadline = left == 0 ? "Сегодня" : left == 1 ? "Завтра" : left + " дн.";
                    passes.add(line(deadline, data.client(s.clientId()), s.type() + "  ·  до " + ClubData.format(s.endDate()),
                            new Color(0xFFF0D5)));
                });
        lists.add(list("Истекают за 7 дней", passes, "Нет абонементов к продлению", "К абонементам",
                () -> open.accept(Section.SUBSCRIPTIONS)));
        add(lists, BorderLayout.CENTER);
    }

    private JPanel metric(String name, String value, Symbol icon, boolean accent) {
        var box = card(new BorderLayout(0, 10), accent ? LIME : Color.WHITE, 20);
        var title = label(name, 14, accent ? INK : MUTED, false);
        title.setIcon(icon);
        title.setIconTextGap(9);
        box.add(title, BorderLayout.NORTH);
        var number = label(value, value.length() > 12 ? 22 : 30, INK, true);
        number.setToolTipText(value);
        box.add(number);
        return box;
    }

    private JPanel rows() {
        var rows = new JPanel(new GridLayout(0, 1));
        rows.setBackground(Color.WHITE);
        return rows;
    }

    private JPanel list(String title, JPanel rows, String empty, String link, Runnable open) {
        var box = card(new BorderLayout(0, 12), Color.WHITE, 20);
        box.add(label(title, 18, INK, true), BorderLayout.NORTH);
        if (rows.getComponentCount() == 0) {
            JLabel message = label(empty, 14, MUTED, false);
            message.setHorizontalAlignment(SwingConstants.CENTER);
            box.add(message);
        } else {
            JPanel top = new JPanel(new BorderLayout());
            top.add(rows, BorderLayout.NORTH);
            var scroll = new JScrollPane(top, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.setBorder(null);
            scroll.getVerticalScrollBar().setUnitIncrement(32);
            box.add(scroll);
        }
        JButton button = button(link, open);
        button.setForeground(TEAL);
        box.add(button, BorderLayout.SOUTH);
        return box;
    }

    private JPanel line(String badge, String name, String details, Color color) {
        var row = panel(new BorderLayout(14, 0));
        row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE),
                BorderFactory.createEmptyBorder(12, 0, 12, 0)));
        var tag = card(new GridBagLayout(), color, 0);
        tag.setPreferredSize(new Dimension(80, 40));
        tag.add(label(badge, 13, INK, true));
        row.add(tag, BorderLayout.WEST);
        var info = panel(new GridLayout(2, 1, 0, 3));
        var client = label(name, 15, INK, true);
        client.setToolTipText(name);
        info.add(client);
        info.add(label(details, 13, MUTED, false));
        row.add(info);
        return row;
    }
}
