package gym.model;

import java.math.BigDecimal;
import java.time.LocalDate;

final class Checks {
    private static final BigDecimal MAX_MONEY = new BigDecimal("999999999.99");

    private Checks() {}

    static void id(long id) {
        if (id < 0) throw new IllegalArgumentException("Некорректный номер записи.");
    }

    static void reference(long id, String label) {
        if (id <= 0) throw new IllegalArgumentException("Выберите " + label + " из списка.");
    }

    static String text(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Заполните поле «" + label + "».");
        value = value.strip();
        if (value.length() > 100 || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Поле «" + label + "»: одна строка до 100 символов.");
        }
        return value;
    }

    static void range(int value, int min, int max, String label) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(label + ": от " + min + " до " + max + ".");
        }
    }

    static BigDecimal money(BigDecimal value, boolean allowZero, String label) {
        if (value == null || value.signum() < 0 || !allowZero && value.signum() == 0
                || value.compareTo(MAX_MONEY) > 0 || value.scale() > 2) {
            throw new IllegalArgumentException(label + ": от " + (allowZero ? "0" : "0,01")
                    + " до 999 999 999,99 ₽, не более двух знаков после запятой.");
        }
        return value.setScale(2);
    }

    static void date(LocalDate date) {
        if (date == null || date.getYear() < 1 || date.getYear() > 9999) {
            throw new IllegalArgumentException("Укажите дату в формате ДД.ММ.ГГГГ.");
        }
    }
}
