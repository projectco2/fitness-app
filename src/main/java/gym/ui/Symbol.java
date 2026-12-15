package gym.ui;

import javax.swing.Icon;
import java.awt.*;
import java.awt.geom.Path2D;

/** Векторные значки масштабируются вместе с интерфейсом, без шрифтовых символов. */
enum Symbol implements Icon {
    BRAND, HOME, CLIENTS, TRAINERS, SUBSCRIPTIONS, TRAININGS, PAYMENTS, REFRESH, SEARCH, PLUS;

    @Override public int getIconWidth() { return this == BRAND ? 32 : 20; }
    @Override public int getIconHeight() { return getIconWidth(); }

    @Override public void paintIcon(Component c, Graphics g, int x, int y) {
        var b = (Graphics2D) g.create();
        b.translate(x, y);
        b.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        b.setColor(c.getForeground());
        b.setStroke(new BasicStroke(1.65f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (this) {
            case BRAND -> {
                b.setColor(Theme.LIME);
                b.fillRoundRect(0, 0, 32, 32, 11, 11);
                b.setColor(Theme.NAV);
                var path = new Path2D.Float();
                path.moveTo(5, 17); path.lineTo(10, 17); path.lineTo(14, 8);
                path.lineTo(18, 24); path.lineTo(22, 15); path.lineTo(27, 15);
                b.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                b.draw(path);
            }
            case HOME -> {
                for (int i = 0; i < 4; i++) b.drawRoundRect(2 + 10 * (i % 2), 2 + 10 * (i / 2), 6, 6, 2, 2);
            }
            case CLIENTS -> {
                b.drawOval(4, 2, 6, 6); b.drawArc(1, 11, 12, 12, 0, 180);
                b.drawArc(10, 2, 6, 6, -80, 160); b.drawArc(9, 11, 10, 12, 0, 80);
            }
            case TRAINERS -> {
                b.rotate(-Math.PI / 4, 10, 10);
                b.drawLine(5, 10, 15, 10);
                for (int i : new int[]{5, 15}) b.drawLine(i, 4, i, 16);
                for (int i : new int[]{2, 18}) b.drawLine(i, 7, i, 13);
            }
            case SUBSCRIPTIONS -> {
                b.drawRoundRect(1, 4, 18, 13, 4, 4); b.drawLine(1, 8, 19, 8); b.drawLine(5, 13, 9, 13);
            }
            case TRAININGS -> {
                b.drawRoundRect(2, 4, 16, 14, 4, 4); b.drawLine(2, 9, 18, 9);
                b.drawLine(6, 2, 6, 6); b.drawLine(14, 2, 14, 6); b.fillOval(6, 12, 3, 3);
            }
            case PAYMENTS -> {
                b.drawRoundRect(2, 3, 16, 14, 4, 4); b.drawRoundRect(11, 8, 8, 5, 3, 3);
                b.drawLine(2, 6, 17, 6);
            }
            case REFRESH -> {
                b.drawArc(3, 3, 14, 14, 35, 285); b.drawLine(16, 1, 16, 6); b.drawLine(11, 6, 16, 6);
            }
            case SEARCH -> { b.drawOval(3, 3, 10, 10); b.drawLine(12, 12, 17, 17); }
            case PLUS -> { b.drawLine(4, 10, 16, 10); b.drawLine(10, 4, 10, 16); }
        }
        b.dispose();
    }
}
