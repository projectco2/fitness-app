package gym.ui;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import static gym.ui.Theme.*;

final class DateField extends JPanel {
    private final JTextField text = new JTextField();
    private final JPopupMenu calendar = new JPopupMenu();

    DateField(LocalDate initial) {
        super(new BorderLayout(5, 0));
        setOpaque(false);
        text.putClientProperty("JTextField.placeholderText", "ДД.ММ.ГГГГ");
        text.getAccessibleContext().setAccessibleName("Дата");
        if (initial != null) text.setText(ClubData.DATE.format(initial));
        add(text);
        var choose = button("", this::showMonth);
        choose.setIcon(Symbol.TRAININGS);
        choose.setToolTipText("Выбрать дату");
        choose.getAccessibleContext().setAccessibleName("Открыть календарь");
        add(choose, BorderLayout.EAST);
    }

    LocalDate value() {
        String raw = text.getText().strip();
        try {
            return LocalDate.parse(raw, raw.contains(".") ? ClubData.DATE : DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Проверьте дату. Пример: 28.02.2026.");
        }
    }

    private void showMonth() {
        LocalDate day;
        try { day = value(); } catch (IllegalArgumentException e) { day = LocalDate.now(); }
        draw(YearMonth.from(day), day);
        calendar.show(this, 0, getHeight());
    }

    private void draw(YearMonth month, LocalDate selected) {
        calendar.removeAll();
        var box = panel(new BorderLayout(0, 6));
        box.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        var header = panel(new BorderLayout());
        header.add(button("‹", () -> draw(month.minusMonths(1), selected)), BorderLayout.WEST);
        header.add(button("›", () -> draw(month.plusMonths(1), selected)), BorderLayout.EAST);
        var title = label(month.format(DateTimeFormatter.ofPattern("LLLL uuuu", ClubData.RU)), 15, INK, true);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title);
        box.add(header, BorderLayout.NORTH);
        var days = panel(new GridLayout(7, 7, 2, 2));
        for (String day : new String[]{"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"}) {
            days.add(new JLabel(day, SwingConstants.CENTER));
        }
        int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 1 - offset; i <= 42 - offset; i++) {
            if (i < 1 || i > month.lengthOfMonth()) {
                days.add(new JLabel());
            } else {
                LocalDate date = month.atDay(i);
                JButton pick = button(Integer.toString(i), () -> choose(date));
                pick.setMargin(new Insets(4, 6, 4, 6));
                if (date.equals(selected)) pick.setBackground(LIME);
                days.add(pick);
            }
        }
        box.add(days);
        box.add(button("Сегодня", () -> choose(LocalDate.now())), BorderLayout.SOUTH);
        calendar.add(box);
        calendar.pack();
        calendar.repaint();
    }

    private void choose(LocalDate date) {
        text.setText(ClubData.DATE.format(date));
        calendar.setVisible(false);
    }
}
