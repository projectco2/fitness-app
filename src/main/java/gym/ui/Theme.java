package gym.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

final class Theme {
    static final Color BG = new Color(0xF2F5F6);
    static final Color INK = new Color(0x152B33);
    static final Color MUTED = new Color(0x5D6F76);
    static final Color LINE = new Color(0xE2E9EB);
    static final Color NAV = new Color(0x10272E);
    static final Color LIGHT = new Color(0xAEC2C5);
    static final Color LIME = new Color(0xC4F57C);
    static final Color TEAL = new Color(0x006854);
    static final Color MINT = new Color(0xDCFAED);
    static final Color RED = new Color(0xB3313A);

    private Theme() {}

    static void install() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", UIManager.getFont("Label.font").deriveFont(14f));
        UIManager.put("Label.foreground", INK);
        UIManager.put("Panel.background", Color.WHITE);
        UIManager.put("Button.arc", 12);
        UIManager.put("Button.margin", new Insets(8, 14, 8, 14));
        UIManager.put("Component.arc", 12);
        UIManager.put("Component.focusColor", TEAL);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("TextField.margin", new Insets(8, 10, 8, 10));
        UIManager.put("ComboBox.padding", new Insets(8, 10, 8, 10));
        UIManager.put("Table.selectionBackground", MINT);
        UIManager.put("Table.selectionForeground", INK);
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TableHeader.background", BG);
        UIManager.put("TableHeader.height", 38);
        UIManager.put("OptionPane.yesButtonText", "Да");
        UIManager.put("OptionPane.noButtonText", "Нет");
        UIManager.put("OptionPane.cancelButtonText", "Отмена");
    }

    static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static JPanel card(LayoutManager layout, Color color, int pad) {
        JPanel card = new JPanel(layout) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D brush = (Graphics2D) g.create();
                brush.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                brush.setColor(color);
                brush.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
                brush.dispose();
                super.paintComponent(g);
            }
        };
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(pad, pad, pad, pad));
        return card;
    }

    static JLabel label(String text, int size, Color foreground, boolean bold) {
        JLabel label = new JLabel();
        label.putClientProperty("html.disable", true);
        label.setText(text);
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, (float) size));
        label.setForeground(foreground);
        return label;
    }

    static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.setForeground(INK);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(event -> action.run());
        return button;
    }

    static JButton primary(String text, Runnable action) {
        JButton button = button(text, action);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        button.putClientProperty(FlatClientProperties.STYLE, "background: #006854; foreground: #ffffff; "
                + "hoverBackground: #005441; pressedBackground: #003F33; borderWidth: 0");
        return button;
    }
}
