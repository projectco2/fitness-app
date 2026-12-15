package gym.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class ValidationTest {
    private final LocalDate day = LocalDate.of(2024, 2, 29);

    @Test void endDateIsInclusiveAndMissingDateIsNotActive() {
        var pass = new Subscription(0, 1, "Разовый", BigDecimal.TEN, 1, day);
        assertEquals(day, pass.endDate());
        assertTrue(pass.activeOn(day));
        assertFalse(pass.activeOn(day.minusDays(1)));
        assertFalse(pass.activeOn(day.plusDays(1)));
        var legacy = new Subscription(1, 1, "Зал", BigDecimal.ONE, 30, null);
        assertFalse(legacy.activeOn(day));
        assertThrows(IllegalArgumentException.class, legacy::validateForSave);
    }

    @ParameterizedTest @ValueSource(strings = {"0", "-12", "0.001", "1000000000"})
    void rejectsIncorrectAmounts(String raw) {
        assertThrows(IllegalArgumentException.class, () -> new Payment(0, 1, null, new BigDecimal(raw), day));
    }

    @Test void rejectsInvalidInputWithoutContactingDatabase() {
        assertThrows(IllegalArgumentException.class, () -> new Client(0, " ", 21, "79999999999"));
        assertThrows(IllegalArgumentException.class, () -> new Client(0, "Иван", 121, "79999999999"));
        assertThrows(IllegalArgumentException.class, () -> new Client(0, "Иван", 23, "abc1234567"));
        assertThrows(IllegalArgumentException.class, () -> new Client(0, "Иван", 23, "123"));
        assertThrows(IllegalArgumentException.class, () -> new Trainer(0, "Иван", "Бокс", BigDecimal.TEN.negate()));
        assertThrows(IllegalArgumentException.class, () -> new Training(0, day, LocalTime.MAX, 1, null, 30));
        assertThrows(IllegalArgumentException.class, () -> new Training(0, day, LocalTime.of(23, 30), 1, null, 31));
        assertThrows(IllegalArgumentException.class, () -> new Subscription(0, 0, "Карта", BigDecimal.ONE, 1, day));
        assertDoesNotThrow(() -> new Training(0, day, LocalTime.of(23, 30), 1, null, 30));
    }
}
