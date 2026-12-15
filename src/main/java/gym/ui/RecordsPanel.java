package gym.ui;

import com.formdev.flatlaf.FlatClientProperties;
import gym.model.*;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static gym.ui.Theme.*;

final class RecordsPanel extends JPanel {
    private final Rows model;
    private final JTable table;
    private final TableRowSorter<Rows> sorter;
    private final JTextField search = new JTextField();
    private final JLabel count = label("", 13, MUTED, false);
    private final JLabel empty = label("", 15, MUTED, false);
    private final JButton edit;
    private final JButton remove;
    private boolean editable;

    RecordsPanel(Kind kind, Consumer<Entity> onEdit, Consumer<Entity> onDelete) {
        super(new BorderLayout());
        setOpaque(false);
        var body = card(new BorderLayout(0, 15), Color.WHITE, 18);
        add(body);
        model = new Rows(kind);
        table = new JTable(model);
        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
        table.setRowHeight(44);
        table.setShowHorizontalLines(true);
        table.setGridColor(LINE);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setFillsViewportHeight(true);
        table.getAccessibleContext().setAccessibleName("Список записей");
        var renderer = new Cell();
        for (int i = 0; i < model.columns.length; i++) {
            var column = table.getColumnModel().getColumn(i);
            column.setCellRenderer(renderer);
            column.setPreferredWidth(model.columns[i].width);
        }
        if (kind == Kind.TRAINING) {
            sorter.setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.ASCENDING),
                    new RowSorter.SortKey(2, SortOrder.ASCENDING)));
        } else if (kind == Kind.PAYMENT) {
            sorter.setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.DESCENDING)));
        }
        var scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Color.WHITE);
        empty.setHorizontalAlignment(SwingConstants.CENTER);
        var center = panel(new BorderLayout());
        center.add(scroll);
        center.add(empty, BorderLayout.SOUTH);
        body.add(center);
        body.add(count, BorderLayout.SOUTH);

        edit = button("Изменить", () -> onEdit.accept(selected()));
        remove = button("Удалить", () -> onDelete.accept(selected()));
        remove.setForeground(RED);
        var actions = panel(new GridLayout(1, 2, 8, 0));
        actions.add(edit);
        actions.add(remove);
        search.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Поиск по таблице");
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Symbol.SEARCH);
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        search.getAccessibleContext().setAccessibleName("Поиск по таблице");
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
            public void changedUpdate(DocumentEvent e) { filter(); }
        });
        var tools = panel(new BorderLayout(18, 0));
        tools.add(search);
        tools.add(actions, BorderLayout.EAST);
        body.add(tools, BorderLayout.NORTH);
        table.getSelectionModel().addListSelectionListener(event -> updateButtons());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) {
                    edit.doClick();
                }
            }
        });
        bind("ENTER", edit);
        bind("DELETE", remove);
        updateButtons();
    }

    private void bind(String key, JButton action) {
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key), key);
        table.getActionMap().put(key, new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { action.doClick(); }
        });
    }

    void setEditable(boolean value) {
        editable = value;
        updateButtons();
    }

    private void updateButtons() {
        edit.setEnabled(editable && table.getSelectedRow() >= 0);
        remove.setEnabled(edit.isEnabled());
    }

    private Entity selected() {
        int selected = table.getSelectedRow();
        return selected < 0 ? null : model.rows.get(table.convertRowIndexToModel(selected));
    }

    void display(ClubData data, long savedId) {
        Entity previous = selected();
        model.display(data);
        long id = savedId > 0 ? savedId : previous == null ? 0 : previous.id();
        if (savedId > 0) search.setText("");
        for (int i = 0; i < model.rows.size(); i++) {
            if (model.rows.get(i).id() != id) continue;
            int row = table.convertRowIndexToView(i);
            if (row >= 0) {
                table.setRowSelectionInterval(row, row);
                table.scrollRectToVisible(table.getCellRect(row, 0, true));
            }
            break;
        }
        updateCount();
    }

    private void filter() {
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        sorter.setRowFilter(query.isEmpty() ? null : new RowFilter<>() {
            @Override public boolean include(Entry<? extends Rows, ? extends Integer> row) {
                for (int i = 0; i < row.getValueCount(); i++) {
                    String text = ClubData.format(row.getValue(i)).toLowerCase(Locale.ROOT);
                    if (text.contains(query)) return true;
                }
                return false;
            }
        });
        updateCount();
    }

    private void updateCount() {
        count.setText("Показано: " + table.getRowCount() + " из " + model.getRowCount());
        empty.setVisible(table.getRowCount() == 0);
        empty.setText(model.rows.isEmpty() ? "Здесь пока нет записей. Добавьте первую с помощью кнопки вверху."
                : "Совпадений нет. Измените поисковый запрос.");
    }

    private static final class Cell extends DefaultTableCellRenderer {
        Cell() { putClientProperty("html.disable", true); }

        @Override public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                                 boolean focus, int row, int column) {
            String text = ClubData.format(value);
            super.getTableCellRendererComponent(table, text, selected, focus, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
            setHorizontalAlignment(value instanceof BigDecimal ? RIGHT : LEFT);
            setToolTipText(text);
            if (column == 0) setForeground(MUTED);
            else if (table.getColumnName(column).equals("Статус")) {
                setForeground(switch (text) {
                    case "Активен" -> TEAL;
                    case "Истёк" -> RED;
                    default -> MUTED;
                });
            } else setForeground(INK);
            return this;
        }
    }

    private record Column(String label, int width, Class<?> type) {
        Column(String label, int width) { this(label, width, String.class); }
    }

    static final class Rows extends AbstractTableModel {
        private final Kind kind;
        private final Column[] columns;
        private List<? extends Entity> rows = List.of();
        private List<Object[]> cells = List.of();

        Rows(Kind kind) {
            this.kind = kind;
            var id = new Column("№", 45, Long.class);
            var client = new Column("Клиент", 162);
            var date = new Column("Дата", 106, LocalDate.class);
            columns = switch (kind) {
                case CLIENT -> new Column[]{id, new Column("ФИО", 250), new Column("Возраст", 100, Integer.class),
                        new Column("Телефон", 190)};
                case TRAINER -> new Column[]{id, new Column("ФИО", 210), new Column("Специализация", 200),
                        new Column("Зарплата", 136, BigDecimal.class)};
                case SUBSCRIPTION -> new Column[]{id, client, new Column("Тариф", 108), new Column("Цена", 92, BigDecimal.class),
                        new Column("Начало", 102, LocalDate.class), new Column("Окончание", 108, LocalDate.class),
                        new Column("Дней", 60, Integer.class), new Column("Статус", 108)};
                case TRAINING -> new Column[]{id, date, new Column("Время", 80, LocalTime.class), new Column("Тренер", 165),
                        client, new Column("Минут", 80, Integer.class)};
                case PAYMENT -> new Column[]{id, date, client, new Column("Абонемент", 172), new Column("Сумма", 128, BigDecimal.class)};
            };
        }

        void display(ClubData data) {
            rows = data.snapshot.rows(kind);
            cells = rows.stream().map(row -> values(data, row)).toList();
            fireTableDataChanged();
        }

        private Object[] values(ClubData data, Entity row) {
            if (row instanceof Client c) return new Object[]{c.id(), c.name(), c.age(), c.phone()};
            if (row instanceof Trainer t) return new Object[]{t.id(), t.name(), t.specialization(), t.salary()};
            if (row instanceof Subscription s) return new Object[]{s.id(), data.client(s.clientId()), s.type(), s.price(),
                    s.startDate(), s.endDate(), s.durationDays(), data.status(s)};
            if (row instanceof Training t) return new Object[]{t.id(), t.date(), t.time(), data.trainer(t.trainerId()),
                    data.client(t.clientId()), t.durationMinutes()};
            Payment p = (Payment) row;
            return new Object[]{p.id(), p.date(), data.client(p.clientId()), data.subscription(p.subscriptionId()), p.amount()};
        }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int col) { return columns[col].label; }
        @Override public Class<?> getColumnClass(int col) { return columns[col].type; }
        @Override public Object getValueAt(int row, int col) { return cells.get(row)[col]; }
    }
}
