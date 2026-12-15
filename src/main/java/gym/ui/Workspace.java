package gym.ui;

import com.formdev.flatlaf.FlatClientProperties;
import gym.model.Entity;
import gym.model.Kind;
import gym.model.Snapshot;
import gym.net.GymClient;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import static gym.ui.Theme.*;

public final class Workspace extends JPanel {
    private final GymClient client;
    private final EnumMap<Section, JButton> menu = new EnumMap<>(Section.class);
    private final JPanel content = panel(new BorderLayout());
    private final JLabel heading = label("", 30, INK, true);
    private final JLabel date = label("", 14, MUTED, false);
    private final JLabel connection = label("Подключение…", 13, LIGHT, false);
    private final JLabel mode = label("", 13, LIME, true);
    private final JLabel notice = label("", 14, RED, false);
    private final JButton refresh = button("Обновить", this::load);
    private final JButton add = primary("", () -> edit(null));
    private ClubData data = new ClubData(Snapshot.empty(), LocalDate.now());
    private RecordsPanel records;
    private Section section;
    private boolean connected;
    private boolean busy;

    public static void launch(int port) {
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            JFrame frame = new JFrame("Темп  /  Управление фитнес-клубом");
            var workspace = new Workspace(new GymClient(port));
            frame.setContentPane(workspace);
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(980, screen.width), Math.min(640, screen.height)));
            frame.setSize(Math.min(1200, screen.width), Math.min(780, screen.height));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            workspace.load();
        });
    }

    Workspace(GymClient client) {
        super(new BorderLayout());
        this.client = client;
        setBackground(BG);
        add(sidebar(), BorderLayout.WEST);
        JPanel body = panel(new BorderLayout(0, 22));
        body.setBorder(BorderFactory.createEmptyBorder(28, 28, 28, 28));
        var header = panel(new BorderLayout(0, 10));
        JPanel caption = panel(new BorderLayout(0, 3));
        caption.add(heading, BorderLayout.NORTH);
        caption.add(date);
        header.add(caption);
        JPanel tools = panel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        refresh.setIcon(Symbol.REFRESH);
        refresh.setToolTipText("Обновить данные (F5)");
        add.setIcon(Symbol.PLUS);
        add.setToolTipText("Добавить запись (Ctrl+N)");
        tools.add(refresh);
        tools.add(add);
        header.add(tools, BorderLayout.EAST);
        notice.setVisible(false);
        header.add(notice, BorderLayout.SOUTH);
        body.add(header, BorderLayout.NORTH);
        body.add(content);
        add(body);
        registerKeyboardAction(e -> refresh.doClick(), KeyStroke.getKeyStroke("F5"), WHEN_IN_FOCUSED_WINDOW);
        registerKeyboardAction(e -> add.doClick(), KeyStroke.getKeyStroke("control N"), WHEN_IN_FOCUSED_WINDOW);
        open(Section.HOME);
    }

    private JPanel sidebar() {
        var side = new JPanel(new BorderLayout());
        side.setPreferredSize(new Dimension(212, 0));
        side.setBackground(NAV);
        side.setBorder(BorderFactory.createEmptyBorder(30, 16, 24, 16));
        var top = panel(new BorderLayout(0, 34));
        var brand = label("ТЕМП", 22, Color.WHITE, true);
        brand.setIcon(Symbol.BRAND);
        brand.setIconTextGap(12);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        top.add(brand, BorderLayout.NORTH);
        var nav = panel(new GridLayout(0, 1, 0, 6));
        for (Section target : Section.values()) {
            JButton item = button(target.title, () -> open(target));
            item.setIcon(Symbol.valueOf(target.name()));
            item.setHorizontalAlignment(SwingConstants.LEFT);
            item.setIconTextGap(12);
            item.setPreferredSize(new Dimension(180, 46));
            item.setFont(item.getFont().deriveFont(15f));
            menu.put(target, item);
            nav.add(item);
        }
        top.add(nav);
        side.add(top, BorderLayout.NORTH);
        var status = panel(new GridLayout(0, 1, 0, 6));
        status.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        status.add(mode);
        status.add(connection);
        side.add(status, BorderLayout.SOUTH);
        return side;
    }

    void open(Section target) {
        if (section == target) return;
        section = target;
        heading.setText(section.title);
        add.setText(section.create);
        menu.forEach((key, item) -> item.putClientProperty(FlatClientProperties.STYLE,
                "borderWidth: 0; arc: 14; " + (key == target
                        ? "background: #C4F57C; foreground: #10272E; hoverBackground: #CEF894; pressedBackground: #B5E773"
                        : "background: #10272E; foreground: #DFE9EB; hoverBackground: #203D45; pressedBackground: #2A4B52")));
        records = target == Section.HOME ? null : new RecordsPanel(target.kind, this::edit, this::delete);
        showData(0);
        updateActions();
    }

    private void showData(long savedId) {
        String day = data.today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM uuuu", ClubData.RU));
        date.setText(Character.toUpperCase(day.charAt(0)) + day.substring(1));
        content.removeAll();
        if (records == null) {
            content.add(new Overview(data, this::open));
        } else {
            records.display(data, savedId);
            content.add(records);
        }
        content.revalidate();
        content.repaint();
    }

    private void edit(Entity old) {
        if (busy || !connected) return;
        Section target = section == Section.HOME ? Section.CLIENTS : section;
        if ((target.kind == Kind.PAYMENT || target.kind == Kind.SUBSCRIPTION) && data.snapshot.clients().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Сначала добавьте клиента.", target.title, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (target.kind == Kind.TRAINING && data.snapshot.trainers().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Сначала добавьте тренера.", target.title, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        var dialog = new EditorDialog(SwingUtilities.getWindowAncestor(this), target, old, data.snapshot,
                (entity, window) -> run(() -> client.save(entity), window));
        dialog.setVisible(true);
    }

    private void delete(Entity entity) {
        if (entity == null || busy || !connected) return;
        int choice = JOptionPane.showOptionDialog(this,
                "Удалить запись №" + entity.id() + " из раздела «" + section.title + "»?\nЭто действие нельзя отменить.",
                "Подтверждение удаления", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE,
                null, new String[]{"Удалить", "Отмена"}, "Отмена");
        if (choice == 0) run(() -> client.delete(entity.kind(), entity.id()), null);
    }

    private void load() {
        if (!busy) run(client::load, null);
    }

    private void run(Callable<GymClient.Result> request, EditorDialog dialog) {
        busy = true;
        updateActions();
        new SwingWorker<GymClient.Result, Void>() {
            @Override protected GymClient.Result doInBackground() throws Exception { return request.call(); }

            @Override protected void done() {
                busy = false;
                try {
                    display(get(), LocalDate.now());
                    if (dialog != null) dialog.dispose();
                } catch (ExecutionException e) {
                    Throwable reason = e.getCause();
                    if (reason instanceof IOException) connected = false;
                    String message = reason instanceof IOException || reason instanceof IllegalArgumentException
                            ? reason.getMessage() : "Не удалось выполнить операцию. Обновите данные.";
                    if (dialog != null) dialog.showError(message);
                    if (dialog == null || !connected) {
                        notice.setText(message);
                        notice.setVisible(true);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    updateActions();
                }
            }
        }.execute();
    }

    void display(GymClient.Result result, LocalDate today) {
        connected = true;
        data = new ClubData(result.snapshot(), today);
        mode.setText(result.demo() ? "Демо · без сохранения" : "Рабочая база");
        notice.setVisible(false);
        showData(result.savedId());
        updateActions();
    }

    private void updateActions() {
        add.setEnabled(connected && !busy);
        refresh.setEnabled(!busy);
        if (records != null) records.setEditable(connected && !busy);
        connection.setText(busy ? "Обмен данными…" : connected ? "Сервер подключён" : "Нет подключения");
    }
}
