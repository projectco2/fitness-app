import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;

public class ServerConnection {

    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 8080;

    public static String sendCommand(String command) {
        try {
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(SERVER_HOST, SERVER_PORT), 3000);
            PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));

            writer.println(command);
            String answer = reader.readLine();
            socket.close();
            return answer;
        } catch (Exception e) {
            System.out.println("Ошибка соединения: " + e.getMessage());
            return "ERROR";
        }
    }
}