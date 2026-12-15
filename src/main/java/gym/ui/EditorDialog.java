package gym.ui;

import gym.model.Entity;
import gym.model.Snapshot;

import javax.swing.*;
import java.awt.*;
import java.util.function.BiConsumer;

import static gym.ui.Theme.*;

final class EditorDialog extends JDialog {
    private final JButton save;
    private final JButton cancel;
    private final JTextArea error = new JTextArea(3, 32);

    EditorDialog(Window owner, Section section, Entity previous, Snapshot data,
                 BiConsumer<Entity, EditorDialog> submit) {
        super(owner, previous == null ? section.create : section.title + "  /  Изменить №" + previous.id(),
                ModalityType.APPLICATION_MODAL);
        var form = new EditorForm(section.kind, previous, data);
        var body = new JPanel(new BorderLayout(0, 12));
        body.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        body.add(form, BorderLayout.NORTH);
        error.setLineWrap(true);
        error.setWrapStyleWord(true);
        error.setEditable(false);
        error.setFocusable(false);
        error.setOpaque(false);
        error.setForeground(RED);
        body.add(error);
        cancel = button("Отмена", this::dispose);
        save = primary("Сохранить", () -> {
            try {
                Entity entity = form.value();
                setSaving(true);
                submit.accept(entity, this);
            } catch (IllegalArgumentException e) {
                showError(e.getMessage());
            }
        });
        JPanel actions = panel(new GridLayout(1, 2, 10, 0));
        actions.add(cancel);
        actions.add(save);
        body.add(actions, BorderLayout.SOUTH);
        setContentPane(body);
        getRootPane().setDefaultButton(save);
        getRootPane().registerKeyboardAction(e -> cancel.doClick(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setSize(440, getHeight());
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    void showError(String message) {
        setSaving(false);
        error.setText(message);
    }

    private void setSaving(boolean saving) {
        error.setText("");
        save.setEnabled(!saving);
        cancel.setEnabled(!saving);
        save.setText(saving ? "Сохранение…" : "Сохранить");
        setDefaultCloseOperation(saving ? DO_NOTHING_ON_CLOSE : DISPOSE_ON_CLOSE);
    }
}
