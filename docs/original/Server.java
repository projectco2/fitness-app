import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;

public class Server {

    public static void main(String[] args) {
        DatabaseHelper.createTables();

        try {
            ServerSocket serverSocket = new ServerSocket(8080);
            System.out.println("Сервер запущен на порту 8080.");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                Thread thread = new Thread(new ClientHandler(clientSocket));
                thread.start();
            }
        } catch (Exception e) {
            System.out.println("Ошибка сервера: " + e.getMessage());
        }
    }
}

class ClientHandler implements Runnable {

    private Socket socket;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
            PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);

            String command = reader.readLine();
            if (command == null) { socket.close(); return; }

            System.out.println("Команда: " + command);

            String[] parts = command.split("\\|");
            String action = parts[0];
            String table = parts[1];

            if (action.equals("GET_ALL")) {
                writer.println(DatabaseHelper.getAll(table));
            } else if (action.equals("ADD")) {
                String[] fields = new String[parts.length - 2];
                for (int i = 2; i < parts.length; i++) {
                    fields[i - 2] = parts[i];
                }
                if (DatabaseHelper.add(table, fields)) writer.println("OK");
                else writer.println("ERROR");
            } else if (action.equals("UPDATE")) {
                int id = Integer.parseInt(parts[2]);
                String[] fields = new String[parts.length - 3];
                for (int i = 3; i < parts.length; i++) {
                    fields[i - 3] = parts[i];
                }
                if (DatabaseHelper.update(table, id, fields)) writer.println("OK");
                else writer.println("ERROR");
            } else if (action.equals("DELETE")) {
                int id = Integer.parseInt(parts[2]);
                writer.println(DatabaseHelper.delete(table, id));
            } else {
                writer.println("ERROR: неизвестная команда");
            }

            socket.close();
        } catch (Exception e) {
            System.out.println("Ошибка клиента: " + e.getMessage());
        }
    }
}