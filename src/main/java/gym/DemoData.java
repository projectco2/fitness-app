package gym;

import gym.db.GymDatabase;
import gym.model.Client;
import gym.model.Payment;
import gym.model.Subscription;
import gym.model.Trainer;
import gym.model.Training;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;

/** Только для новой временной базы. Все примеры вымышлены. */
final class DemoData {
    private DemoData() {}

    static void fill(GymDatabase db, LocalDate today) throws SQLException {
        long yoga = db.save(new Trainer(0, "Мария Орлова", "Йога", BigDecimal.valueOf(65000)));
        long strength = db.save(new Trainer(0, "Денис Ким", "Силовая тренировка", BigDecimal.valueOf(82000)));
        long cardio = db.save(new Trainer(0, "Полина Власова", "Кардио", BigDecimal.valueOf(72000)));
        String[] names = {"Елена Смирнова", "Артём Соколов", "Вера Летова", "Олег Волков",
                "Кира Белова", "Роман Казаков", "Лев Зотов", "Лилия Тихонова"};
        int[] daysLeft = {0, 2, 5, 10, 14, 21, -4, 33};
        long[] clients = new long[names.length];
        for (int i = 0; i < names.length; i++) {
            clients[i] = db.save(new Client(0, names[i], 22 + i * 3, "+7 (000) 000-00-0" + i));
            BigDecimal price = BigDecimal.valueOf(i % 2 == 0 ? 3200 : 4900);
            long pass = db.save(new Subscription(0, clients[i], i % 2 == 0 ? "Дневной" : "Безлимит",
                    price, 30, today.plusDays(daysLeft[i] - 29L)));
            db.save(new Payment(0, clients[i], pass, price, today.minusDays(i / 2)));
        }
        db.save(new Training(0, today, LocalTime.of(9, 0), yoga, clients[0], 45));
        db.save(new Training(0, today, LocalTime.of(11, 30), strength, clients[3], 60));
        db.save(new Training(0, today, LocalTime.of(15, 0), cardio, clients[1], 45));
        db.save(new Training(0, today, LocalTime.of(18, 30), yoga, null, 60));
        db.save(new Training(0, today.plusDays(1), LocalTime.of(10, 0), strength, clients[4], 90));
    }
}
