package gym.ui;

import gym.model.*;
import gym.net.GymClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WorkspaceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);
    private static final Snapshot DATA = new Snapshot(
            List.of(new Client(5, "Анна", 26, "89001111111"), new Client(22, "Вера", 7, "89002222222")),
            List.of(new Trainer(14, "Евгений", "Бокс", BigDecimal.TEN)),
            List.of(new Subscription(16, 5, "Утро", new BigDecimal("2500.06"), 30, DAY)),
            List.of(new Training(3, DAY, LocalTime.of(9, 0), 14, 5L, 60)),
            List.of(new Payment(6, 5, 16L, BigDecimal.TEN, DAY)));

    @BeforeAll static void install() throws Exception {
        SwingUtilities.invokeAndWait(Theme::install);
    }

    @Test void allSectionsShowReadOnlyRowsAndFormsPreserveEachIdAndValue() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var workspace = new Workspace(new GymClient(0));
            workspace.display(new GymClient.Result(DATA, true, 0), DAY);
            for (Section section : Section.values()) {
                workspace.open(section);
                if (section == Section.HOME) continue;
                JTable table = find(workspace, JTable.class).get(0);
                var scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, table);
                assertSame(table.getTableHeader(), scroll.getColumnHeader().getView());
                assertEquals(DATA.rows(section.kind).size(), table.getRowCount());
                for (int col = 0; col < table.getColumnCount(); col++) assertFalse(table.isCellEditable(0, col));
                Entity entity = DATA.rows(section.kind).get(0);
                assertEquals(entity, new EditorForm(section.kind, entity, DATA).value());
                assertThrows(IllegalArgumentException.class, () -> new EditorForm(section.kind, null, DATA).value());
            }
        });
    }

    @Test void editingSortedAndFilteredRowsUsesTheDatabaseId() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicReference<Entity> target = new AtomicReference<>();
            var panel = new RecordsPanel(Kind.CLIENT, target::set, target::set);
            panel.display(new ClubData(DATA, DAY), 0);
            panel.setEditable(true);
            var table = find(panel, JTable.class).get(0);
            table.getRowSorter().toggleSortOrder(2);
            table.setRowSelectionInterval(0, 0);
            table.getActionMap().get("ENTER").actionPerformed(null);
            assertEquals(22, target.get().id());
            JTextField filter = find(panel, JTextField.class).get(0);
            filter.setText("Анн");
            assertEquals(1, table.getRowCount());
            table.setRowSelectionInterval(0, 0);
            table.getActionMap().get("DELETE").actionPerformed(null);
            assertEquals(5, target.get().id());
            filter.setText("[");
            assertEquals(0, table.getRowCount());
        });
    }

    @Test void changingPayerClearsOtherClientsPassAndCalendarChecksDates() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var form = new EditorForm(Kind.PAYMENT, DATA.payments().get(0), DATA);
            var combos = find(form, JComboBox.class);
            combos.get(0).setSelectedIndex(2);
            assertFalse(combos.get(1).isEnabled());
            Payment updated = (Payment) form.value();
            assertEquals(22, updated.clientId());
            assertNull(updated.subscriptionId());
            DateField date = find(form, DateField.class).get(0);
            var input = find(date, JTextField.class).get(0);
            input.setText("31.02.2026");
            assertThrows(IllegalArgumentException.class, form::value);
            input.setText("29.02.2024");
            assertEquals(LocalDate.of(2024, 2, 29), date.value());
        });
    }

    private static <T> List<T> find(Container root, Class<T> type) {
        List<T> components = new ArrayList<>();
        for (Component component : root.getComponents()) {
            if (type.isInstance(component)) components.add(type.cast(component));
            if (component instanceof Container container) components.addAll(find(container, type));
        }
        return components;
    }
}
