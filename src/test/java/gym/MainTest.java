package gym;

import gym.db.GymDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class MainTest {
    @Test void parsesPathsAndPreventsUsingDemoWithARealFile() {
        assertEquals(new Main.Options("start", Path.of("gym.db"), 8080), Main.Options.parse(new String[0]));
        assertEquals(new Main.Options("server", Path.of("мой зал.db"), 9001),
                Main.Options.parse(new String[]{"server", "--db", "мой зал.db", "--port", "9001"}));
        assertEquals(0, Main.Options.parse(new String[]{"demo"}).port());
        for (String invalid : new String[]{"demo --db gym.db", "client --db gym.db", "server --port 0",
                "server --port 65536", "start --db", "server --port abc", "noSuchMode"}) {
            assertThrows(IllegalArgumentException.class, () -> Main.Options.parse(invalid.split(" ")));
        }
    }

    @Test void demoHasActiveExpiredAndFuturePassesAndTodaysSchedule(@TempDir Path temp) throws SQLException {
        var db = new GymDatabase(temp.resolve("тест.db"));
        db.initialize();
        LocalDate day = LocalDate.of(2026, 12, 15);
        DemoData.fill(db, day);
        var result = db.load();
        assertEquals(6, result.subscriptions().stream().filter(s -> s.activeOn(day)).count());
        assertTrue(result.subscriptions().stream().anyMatch(s -> s.startDate().isAfter(day)));
        assertTrue(result.subscriptions().stream().anyMatch(s -> s.endDate().isBefore(day)));
        assertEquals(4, result.trainings().stream().filter(t -> t.date().equals(day)).count());
    }
}
