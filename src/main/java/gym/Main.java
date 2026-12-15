package gym;

import gym.db.GymDatabase;
import gym.net.GymServer;
import gym.ui.Workspace;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.BindException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public final class Main {
    private static final String HELP = """
            Темп - управление фитнес-клубом
            java -jar target/fitness-app.jar [режим] [параметры]
              start   Запустить сервер и клиент (по умолчанию)
              demo    Открыть примеры во временной базе, без параметров
              server  Запустить только сервер
              client  Подключиться к работающему серверу
            --db <файл>       Путь к SQLite для start/server (по умолчанию gym.db)
            --port <1..65535> Порт на 127.0.0.1 (по умолчанию 8080)
            """;

    private Main() {}

    public static void main(String[] args) {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            System.out.print(HELP);
            return;
        }
        try {
            launch(Options.parse(args));
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage() + "\n" + HELP);
            System.exit(2);
        } catch (IOException | SQLException | InterruptedException e) {
            System.err.println("Запуск не удался: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void launch(Options options) throws IOException, SQLException, InterruptedException {
        String mode = options.mode();
        if (!mode.equals("server") && GraphicsEnvironment.isHeadless()) {
            throw new IOException("Для клиента нужен графический рабочий стол. Для сервера укажите режим server.");
        }
        if (mode.equals("client")) {
            Workspace.launch(options.port());
            return;
        }
        boolean demo = mode.equals("demo");
        Path file = demo ? Files.createTempFile("fitness-demo-", ".db") : options.file().toAbsolutePath().normalize();
        if (demo) file.toFile().deleteOnExit();
        var database = new GymDatabase(file);
        // Сначала занимаем порт: конфликт с другой копией не должен запускать миграцию.
        try (var server = new GymServer(options.port(), database, demo)) {
            Path backup = database.initialize();
            if (backup != null) System.out.println("Исходная база сохранена: " + backup);
            if (demo) DemoData.fill(database, LocalDate.now());
            System.out.println(demo ? "Демо: изменения временные." : "База: " + file);
            System.out.println("Сервер запущен на 127.0.0.1:" + server.port());
            if (mode.equals("server")) {
                server.serve();
            } else {
                launchClient(server);
            }
        } catch (BindException e) {
            throw new IOException("Порт " + options.port() + " занят. Подключитесь в режиме client или задайте --port.", e);
        }
    }

    private static void launchClient(GymServer server) throws IOException, InterruptedException {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process client = new ProcessBuilder(java, "--enable-native-access=ALL-UNNAMED", "-cp",
                System.getProperty("java.class.path"), Main.class.getName(), "client", "--port",
                Integer.toString(server.port())).inheritIO().start();
        client.onExit().thenRun(() -> {
            try {
                server.close();
            } catch (IOException e) {
                System.err.println("Ошибка остановки сервера: " + e.getMessage());
            }
        });
        try {
            server.serve();
            if (client.waitFor() != 0) throw new IOException("Клиент завершился с ошибкой.");
        } finally {
            if (client.isAlive()) client.destroy();
        }
    }

    record Options(String mode, Path file, int port) {
        static Options parse(String[] args) {
            String mode = args.length == 0 ? "start" : args[0];
            if (!List.of("start", "server", "client", "demo").contains(mode)) {
                throw new IllegalArgumentException("Неизвестный режим: " + mode);
            }
            if (mode.equals("demo") && args.length > 1) {
                throw new IllegalArgumentException("Демо использует отдельную временную базу и свободный порт.");
            }
            Path file = Path.of("gym.db");
            int port = mode.equals("demo") ? 0 : 8080;
            for (int i = 1; i < args.length; i += 2) {
                if (i + 1 == args.length) throw new IllegalArgumentException("Не указано значение " + args[i]);
                String value = args[i + 1];
                if (args[i].equals("--port")) {
                    if (!value.matches("[0-9]{1,5}") || Integer.parseInt(value) < 1 || Integer.parseInt(value) > 65535) {
                        throw new IllegalArgumentException("Порт должен быть числом от 1 до 65535.");
                    }
                    port = Integer.parseInt(value);
                } else if (args[i].equals("--db") && !mode.equals("client") && !value.isBlank()) {
                    file = Path.of(value);
                } else {
                    throw new IllegalArgumentException("Недопустимый параметр: " + args[i]);
                }
            }
            return new Options(mode, file, port);
        }
    }
}
