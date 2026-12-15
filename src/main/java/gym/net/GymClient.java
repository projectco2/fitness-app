package gym.net;

import gym.model.Entity;
import gym.model.Kind;
import gym.model.Snapshot;
import gym.net.Protocol.Operation;
import gym.net.Protocol.Reply;
import gym.net.Protocol.Request;

import java.io.IOException;
import java.net.Socket;

public final class GymClient {
    public record Result(Snapshot snapshot, boolean demo, long savedId) {}

    private final int port;
    private String revision;

    public GymClient(int port) {
        this.port = port;
    }

    public Result load() throws IOException {
        return exchange(new Request(Operation.LOAD, null, 0, null, null));
    }

    public Result save(Entity entity) throws IOException {
        entity.validateForSave();
        return exchange(Request.save(entity, revision));
    }

    public Result delete(Kind kind, long id) throws IOException {
        return exchange(new Request(Operation.DELETE, kind, id, null, revision));
    }

    private Result exchange(Request request) throws IOException {
        try (var socket = new Socket()) {
            socket.connect(Protocol.address(port), 2000);
            socket.setSoTimeout(10000);
            Protocol.sendRequest(socket, request);
            Reply reply = Protocol.readReply(socket);
            if (reply.error() != null) throw new IllegalArgumentException(reply.error());
            if (reply.snapshot() == null || reply.revision() == null) throw new IOException("Нет данных в ответе сервера.");
            revision = reply.revision();
            return new Result(reply.snapshot(), reply.demo(), reply.savedId());
        } catch (IOException e) {
            String hint = request.operation() == Operation.LOAD ? "Проверьте запуск сервера."
                    : "Перед повтором обновите данные: операция могла выполниться.";
            throw new IOException("Нет ответа от сервера на порту " + port + ". " + hint, e);
        }
    }
}
