import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class ClientApp extends JFrame {

    public ClientApp() {
        setTitle("Фитнес Клуб - Управление");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Клиенты", new TablePanel("clients",
                new String[]{"ID", "ФИО", "Возраст", "Телефон"},
                new String[]{"ФИО", "Возраст", "Телефон"}));
        tabs.addTab("Тренеры", new TablePanel("trainers",
                new String[]{"ID", "ФИО", "Специализация", "Зарплата"},
                new String[]{"ФИО", "Специализация", "Зарплата"}));
        tabs.addTab("Абонементы", new TablePanel("subscriptions",
                new String[]{"ID", "ID клиента", "Тип", "Цена", "Срок действия"},
                new String[]{"ID клиента", "Тип", "Цена", "Срок действия"}));
        tabs.addTab("Тренировки", new TablePanel("trainings",
                new String[]{"ID", "Дата", "ID тренера", "Длительность"},
                new String[]{"Дата", "ID тренера", "Длительность"}));
        tabs.addTab("Оплаты", new TablePanel("payments",
                new String[]{"ID", "ID клиента", "Сумма", "Дата"},
                new String[]{"ID клиента", "Сумма", "Дата"}));

        add(tabs);
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new ClientApp();
            }
        });
    }
}

class TablePanel extends JPanel {

    private String tableName;
    private String[] columnNames;
    private String[] fieldNames;

    private JTable table;
    private DefaultTableModel tableModel;
    private JTextField[] inputFields;

    public TablePanel(String tableName, String[] columnNames, String[] fieldNames) {
        this.tableName = tableName;
        this.columnNames = columnNames;
        this.fieldNames = fieldNames;

        setLayout(new BorderLayout());

        tableModel = new DefaultTableModel(columnNames, 0);
        table = new JTable(tableModel);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel();
        bottom.setLayout(new GridLayout(2, fieldNames.length + 1));

        for (int i = 0; i < fieldNames.length; i++) {
            bottom.add(new JLabel(fieldNames[i]));
        }
        bottom.add(new JLabel(""));

        inputFields = new JTextField[fieldNames.length];
        for (int i = 0; i < fieldNames.length; i++) {
            inputFields[i] = new JTextField();
            bottom.add(inputFields[i]);
        }
        bottom.add(new JLabel(""));

        JPanel buttons = new JPanel();
        JButton addBtn = new JButton("Добавить");
        JButton editBtn = new JButton("Изменить");
        JButton deleteBtn = new JButton("Удалить");
        JButton refreshBtn = new JButton("Обновить");
        buttons.add(addBtn);
        buttons.add(editBtn);
        buttons.add(deleteBtn);
        buttons.add(refreshBtn);

        JPanel south = new JPanel();
        south.setLayout(new BorderLayout());
        south.add(bottom, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);

        addBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) { addRecord(); }
        });

        editBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) { editRecord(); }
        });

        deleteBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) { deleteRecord(); }
        });

        refreshBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) { loadData(); }
        });

        loadData();
    }

    private void loadData() {
        tableModel.setRowCount(0);
        String answer = ServerConnection.sendCommand("GET_ALL|" + tableName);

        if (answer == null || answer.equals("ERROR") || answer.equals("ПУСТО")) {
            return;
        }

        String[] rows = answer.split(";");
        for (String row : rows) {
            if (row.equals("")) continue;
            String[] parts = row.split("\t", -1);
            tableModel.addRow(parts);
        }
    }

    private void addRecord() {
        String command = "ADD|" + tableName;
        for (int i = 0; i < inputFields.length; i++) {
            String value = inputFields[i].getText().trim();
            if (value.equals("")) {
                JOptionPane.showMessageDialog(this, "Заполните все поля!");
                return;
            }
            command = command + "|" + value;
        }

        String answer = ServerConnection.sendCommand(command);
        if (answer != null && answer.equals("OK")) {
            clearFields();
            loadData();
        } else {
            JOptionPane.showMessageDialog(this, "Ошибка добавления: " + answer);
        }
    }

    private void editRecord() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Выберите строку в таблице!");
            return;
        }

        String id = tableModel.getValueAt(row, 0).toString();
        String command = "UPDATE|" + tableName + "|" + id;
        for (int i = 0; i < inputFields.length; i++) {
            String value = inputFields[i].getText().trim();
            if (value.equals("")) {
                JOptionPane.showMessageDialog(this, "Заполните все поля!");
                return;
            }
            command = command + "|" + value;
        }

        String answer = ServerConnection.sendCommand(command);
        if (answer != null && answer.equals("OK")) {
            clearFields();
            loadData();
        } else {
            JOptionPane.showMessageDialog(this, "Ошибка изменения: " + answer);
        }
    }

    private void deleteRecord() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Выберите строку!");
            return;
        }

        String id = tableModel.getValueAt(row, 0).toString();

        int choice = JOptionPane.showConfirmDialog(this,
                "Удалить запись с ID " + id + "?", "Подтверждение",
                JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;

        String answer = ServerConnection.sendCommand("DELETE|" + tableName + "|" + id);

        if (answer != null && answer.startsWith("OK")) {
            loadData();
        } else {
            JOptionPane.showMessageDialog(this, answer);
        }
    }

    private void clearFields() {
        for (JTextField field : inputFields) {
            field.setText("");
        }
    }
}