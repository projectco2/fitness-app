package gym.net;

import com.fasterxml.jackson.core.JsonProcessingException;
import gym.db.GymDatabase;
import gym.net.Protocol.Reply;
import gym.net.Protocol.Request;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Локальный сервер для рабочего места администратора. */
public final class GymServer implements AutoCloseable {
    private final GymDatabase database;
    private final boolean demo;
    private final ServerSocket listener;
    private String revision = UUID.randomUUID().toString();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(32));

    public GymServer(int port, GymDatabase database, boolean demo) throws IOException {
        this.database = database;
        this.demo = demo;
        listener = new ServerSocket();
        try {
            listener.bind(Protocol.address(port));
        } catch (IOException e) {
            listener.close();
            throw e;
        }
    }

    public int port() {
        return listener.getLocalPort();
    }

    public void serve() throws IOException {
        while (!listener.isClosed()) {
            try {
                Socket client = listener.accept();
                try {
                    workers.execute(() -> handle(client));
                } catch (RejectedExecutionException full) {
                    client.close();
                }
            } catch (SocketException e) {
                if (!listener.isClosed()) throw e;
            }
        }
    }

    private void handle(Socket client) {
        try (client) {
            client.setSoTimeout(5000);
            Reply reply;
            try {
                reply = execute(Protocol.readRequest(client));
            } catch (JsonProcessingException e) {
                String reason = e.getCause() instanceof IllegalArgumentException cause
                        ? cause.getMessage() : "Проверьте формат и типы полей запроса.";
                reply = Reply.failure(reason);
            } catch (IllegalArgumentException e) {
                reply = Reply.failure(e.getMessage());
            } catch (SQLException e) {
                System.err.println("Ошибка SQLite (код " + e.getErrorCode() + "): " + e.getMessage());
                reply = Reply.failure("Ошибка базы данных. Обновите список перед повтором.");
            }
            Protocol.sendReply(client, reply);
        } catch (IOException e) {
            // Тайм-аут, разрыв соединения или некорректная длина: закрываем только этот сокет.
        }
    }

    // Сверка версии, запись и выдача следующего снимка неделимы для других клиентов.
    private synchronized Reply execute(Request request) throws SQLException, JsonProcessingException {
        if (request.operation() == null) throw new IllegalArgumentException("Не указана операция.");
        long savedId = 0;
        if (request.operation() != Protocol.Operation.LOAD) {
            if (!revision.equals(request.revision())) {
                return Reply.failure("Данные изменились. Закройте форму, нажмите «Обновить» и повторите операцию.");
            }
            if (request.operation() == Protocol.Operation.SAVE) savedId = database.save(request.entity());
            else database.delete(request.kind(), request.id());
            revision = UUID.randomUUID().toString();
        }
        return new Reply(database.load(), demo, savedId, revision, null);
    }

    @Override public void close() throws IOException {
        listener.close();
        workers.shutdown();
    }
}
