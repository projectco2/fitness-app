package gym.net;

import gym.db.GymDatabase;
import gym.model.Client;
import gym.model.Kind;
import gym.model.Payment;
import gym.model.Snapshot;
import gym.model.Subscription;
import gym.model.Trainer;
import gym.model.Training;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolTest {
    private GymServer server;
    private FutureTask<Void> serving;
    private GymClient client;

    @BeforeEach void start(@TempDir Path temp) throws Exception {
        GymDatabase db = new GymDatabase(temp.resolve("тест.db"));
        db.initialize();
        server = new GymServer(0, db, true);
        serving = new FutureTask<>(() -> { server.serve(); return null; });
        new Thread(serving, "test-server").start();
        client = new GymClient(server.port());
    }

    @AfterEach void stop() throws Exception {
        if (server != null) server.close();
        if (serving != null) serving.get(3, TimeUnit.SECONDS);
    }

    @Test void exchangesAllFiveTypesAndKeepsPunctuation() throws Exception {
        LocalDate day = LocalDate.of(2026, 12, 17);
        BigDecimal price = new BigDecimal("990.50");
        String phone = "+7 000 011 22 33";
        String name = "О'Нил | Маша; Щ";
        assertTrue(client.load().demo());
        long c = client.save(new Client(0, name, 25, phone)).savedId();
        long t = client.save(new Trainer(0, "Пётр", "Йога", BigDecimal.ZERO)).savedId();
        long s = client.save(new Subscription(0, c, "Полный", price, 31, day)).savedId();
        long a = client.save(new Training(0, day, LocalTime.of(9, 0), t, c, 60)).savedId();
        long p = client.save(new Payment(0, c, s, price, day)).savedId();
        var snapshot = new GymClient(server.port()).load().snapshot();
        assertEquals(new Client(c, name, 25, phone), snapshot.clients().get(0));
        assertEquals(price, snapshot.payments().get(0).amount());
        assertEquals(day, snapshot.subscriptions().get(0).startDate());
        assertEquals(LocalTime.of(9, 0), snapshot.trainings().get(0).time());
        var edit = new Client(c, "Новое имя", 26, phone);
        assertEquals(edit, client.save(edit).snapshot().clients().get(0));
        assertThrows(IllegalArgumentException.class, () -> client.delete(Kind.CLIENT, c));
        assertThrows(IllegalArgumentException.class, () -> client.save(new Payment(0, 999, null, price, day)));
        client.delete(Kind.TRAINING, a);
        client.delete(Kind.PAYMENT, p);
        client.delete(Kind.SUBSCRIPTION, s);
        client.delete(Kind.TRAINER, t);
        assertEquals(Snapshot.empty(), client.delete(Kind.CLIENT, c).snapshot());
    }

    @Test void staleClientCannotOverwriteOrDeleteNewerData() throws Exception {
        client.load();
        long id = client.save(new Client(0, "Иван", 21, "79999999999")).savedId();
        GymClient second = new GymClient(server.port());
        second.load();
        var updated = new Client(id, "Иван", 21, "70000000000");
        client.save(updated);
        assertThrows(IllegalArgumentException.class, () -> second.save(new Client(id, "Иван", 22, "79999999999")));
        assertThrows(IllegalArgumentException.class, () -> second.delete(Kind.CLIENT, id));
        assertEquals(updated, second.load().snapshot().clients().get(0));
        assertEquals(Snapshot.empty(), second.delete(Kind.CLIENT, id).snapshot());
    }

    @Test void badRequestsAreRejectedBeforeWriting() throws Exception {
        String revision;
        try (Socket socket = connect()) {
            Protocol.sendRequest(socket, new Protocol.Request(Protocol.Operation.LOAD, null, 0, null, null));
            revision = Protocol.readReply(socket).revision();
        }
        for (String request : new String[]{"{", "{\"operation\":\"DROP\"}", """
                {"operation":"SAVE","kind":"CLIENT","id":0,"data":{"id":0,"name":"Тест","age":-1,"phone":"1234567"}}
                """, """
                {"operation":"SAVE","kind":"CLIENT","id":0,"data":{"id":0,"name":"Тест","age":27.5,"phone":"1234567"}}
                """, """
                {"operation":"SAVE","kind":"CLIENT","id":3,"data":{"id":0,"name":"Тест","age":27,"phone":"1234567"}}
                """}) {
            try (Socket socket = connect()) {
                var out = new DataOutputStream(socket.getOutputStream());
                byte[] bytes = request.replace("\"kind\":", "\"revision\":\"" + revision + "\",\"kind\":")
                        .getBytes(StandardCharsets.UTF_8);
                out.writeInt(bytes.length);
                out.write(bytes);
                var error = Protocol.readReply(socket);
                assertNotNull(error.error());
                assertNull(error.snapshot());
            }
        }
        try (Socket socket = connect()) {
            new DataOutputStream(socket.getOutputStream()).writeInt(Integer.MAX_VALUE);
            assertEquals(-1, socket.getInputStream().read());
        }
        assertEquals(Snapshot.empty(), client.load().snapshot());
    }

    @Test void stoppedServerIsNotAnEmptyDatabase() throws Exception {
        server.close();
        assertThrows(IOException.class, client::load);
    }

    private Socket connect() throws IOException {
        Socket socket = new Socket();
        socket.connect(Protocol.address(server.port()), 2000);
        socket.setSoTimeout(5000);
        return socket;
    }
}
