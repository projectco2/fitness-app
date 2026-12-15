package gym.net;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import gym.model.Entity;
import gym.model.Kind;
import gym.model.Snapshot;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Запрос ограничен размером одной формы. Снимок передаётся потоком JSON до конца соединения. */
final class Protocol {
    private static final int REQUEST_LIMIT = 16 * 1024;
    private static final JsonMapper JSON = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .build();

    private Protocol() {}

    static InetSocketAddress address(int port) {
        return new InetSocketAddress("127.0.0.1", port);
    }

    enum Operation { LOAD, SAVE, DELETE }

    record Request(Operation operation, Kind kind, long id, JsonNode data, String revision) {
        static Request save(Entity entity, String revision) {
            return new Request(Operation.SAVE, entity.kind(), entity.id(), JSON.valueToTree(entity), revision);
        }

        Entity entity() throws JsonProcessingException {
            if (kind == null || data == null || !data.isObject()) {
                throw new IllegalArgumentException("Укажите тип и данные записи.");
            }
            Entity entity = JSON.treeToValue(data, kind.type());
            if (entity.id() != id) throw new IllegalArgumentException("Номера записи не совпадают.");
            return entity;
        }
    }

    record Reply(Snapshot snapshot, boolean demo, long savedId, String revision, String error) {
        static Reply failure(String error) {
            return new Reply(null, false, 0, null, error);
        }
    }

    static Request readRequest(Socket socket) throws IOException {
        var in = new DataInputStream(socket.getInputStream());
        int size = in.readInt();
        if (size <= 0 || size > REQUEST_LIMIT) throw new IOException("Недопустимый размер сообщения.");
        byte[] bytes = new byte[size];
        in.readFully(bytes);
        Request result = JSON.readValue(bytes, Request.class);
        if (result == null) throw new IOException("Получено пустое сообщение.");
        return result;
    }

    static Reply readReply(Socket socket) throws IOException {
        Reply reply = JSON.readValue(socket.getInputStream(), Reply.class);
        if (reply == null) throw new IOException("Получен пустой ответ.");
        return reply;
    }

    static void sendReply(Socket socket, Reply reply) throws IOException {
        JSON.writeValue(socket.getOutputStream(), reply);
    }

    static void sendRequest(Socket socket, Request message) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(message);
        var out = new DataOutputStream(socket.getOutputStream());
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }
}
