package gym.model;

import java.time.LocalDate;
import java.time.LocalTime;

public record Training(long id, LocalDate date, LocalTime time, long trainerId, Long clientId,
                       int durationMinutes) implements Entity {
    public Training {
        Checks.id(id);
        Checks.date(date);
        Checks.reference(trainerId, "тренера");
        if (clientId != null) Checks.reference(clientId, "клиента");
        Checks.range(durationMinutes, 1, 720, "Длительность в минутах");
        if (time != null) {
            if (time.getSecond() != 0 || time.getNano() != 0) {
                throw new IllegalArgumentException("Время тренировки указывается с точностью до минуты.");
            }
            if (time.toSecondOfDay() / 60 + durationMinutes > 1440) {
                throw new IllegalArgumentException("Тренировка должна закончиться до конца дня.");
            }
        }
    }

    @Override public Kind kind() { return Kind.TRAINING; }

    @Override public void validateForSave() {
        if (time == null) throw new IllegalArgumentException("Укажите время тренировки в формате ЧЧ:ММ.");
    }
}
