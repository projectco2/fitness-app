import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class DatabaseHelper {

    private static final String DB_URL = "jdbc:sqlite:gym.db";

    public static void createTables() {
        try {
            Connection connection = DriverManager.getConnection(DB_URL);
            Statement statement = connection.createStatement();

            statement.execute("CREATE TABLE IF NOT EXISTS clients (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, " +
                    "age INTEGER, " +
                    "phone TEXT)");

            statement.execute("CREATE TABLE IF NOT EXISTS trainers (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, " +
                    "specialization TEXT, " +
                    "salary REAL)");

            statement.execute("CREATE TABLE IF NOT EXISTS subscriptions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "client_id INTEGER, " +
                    "type TEXT NOT NULL, " +
                    "price REAL, " +
                    "duration_days INTEGER, " +
                    "FOREIGN KEY (client_id) REFERENCES clients(id))");

            statement.execute("CREATE TABLE IF NOT EXISTS trainings (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "date TEXT, " +
                    "trainer_id INTEGER, " +
                    "duration INTEGER, " +
                    "FOREIGN KEY (trainer_id) REFERENCES trainers(id))");

            statement.execute("CREATE TABLE IF NOT EXISTS payments (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "client_id INTEGER, " +
                    "amount REAL, " +
                    "date TEXT, " +
                    "FOREIGN KEY (client_id) REFERENCES clients(id))");

            statement.close();
            connection.close();
            System.out.println("Таблицы созданы.");
        } catch (Exception e) {
            System.out.println("Ошибка при создании таблиц: " + e.getMessage());
        }
    }

    public static boolean add(String table, String[] fields) {
        try {
            Connection connection = DriverManager.getConnection(DB_URL);
            String columns = getColumns(table, connection);
            String placeholders = "";
            for (int i = 0; i < fields.length; i++) {
                if (i > 0) placeholders = placeholders + ", ";
                placeholders = placeholders + "?";
            }

            String sql = "INSERT INTO " + table + " (" + columns + ") VALUES (" + placeholders + ")";
            PreparedStatement ps = connection.prepareStatement(sql);
            for (int i = 0; i < fields.length; i++) {
                ps.setString(i + 1, fields[i]);
            }
            ps.executeUpdate();

            ps.close();
            connection.close();
            return true;
        } catch (Exception e) {
            System.out.println("Ошибка добавления: " + e.getMessage());
            return false;
        }
    }

    public static String getAll(String table) {
        String result = "";
        try {
            Connection connection = DriverManager.getConnection(DB_URL);
            Statement statement = connection.createStatement();
            ResultSet rs = statement.executeQuery("SELECT * FROM " + table);

            int columnCount = rs.getMetaData().getColumnCount();

            while (rs.next()) {
                for (int i = 1; i <= columnCount; i++) {
                    if (i > 1) result = result + "\t";
                    result = result + rs.getString(i);
                }
                result = result + ";";
            }

            rs.close();
            statement.close();
            connection.close();
        } catch (Exception e) {
            System.out.println("Ошибка чтения: " + e.getMessage());
        }
        if (result.equals("")) return "ПУСТО";
        return result;
    }

    public static boolean update(String table, int id, String[] fields) {
        try {
            Connection connection = DriverManager.getConnection(DB_URL);
            Statement statement = connection.createStatement();

            ResultSet check = statement.executeQuery("SELECT * FROM " + table + " WHERE id = " + id);
            if (!check.next()) {
                check.close();
                statement.close();
                connection.close();
                return false;
            }

            int columnCount = check.getMetaData().getColumnCount();
            String setPart = "";
            for (int i = 2; i <= columnCount; i++) {
                String columnName = check.getMetaData().getColumnName(i);
                if (i > 2) setPart = setPart + ", ";
                setPart = setPart + columnName + " = ?";
            }
            check.close();
            statement.close();

            String sql = "UPDATE " + table + " SET " + setPart + " WHERE id = ?";
            PreparedStatement ps = connection.prepareStatement(sql);
            for (int i = 0; i < fields.length; i++) {
                ps.setString(i + 1, fields[i]);
            }
            ps.setInt(fields.length + 1, id);
            ps.executeUpdate();

            ps.close();
            connection.close();
            return true;
        } catch (Exception e) {
            System.out.println("Ошибка обновления: " + e.getMessage());
            return false;
        }
    }

    public static String delete(String table, int id) {
        try {
            Connection connection = DriverManager.getConnection(DB_URL);
            Statement statement = connection.createStatement();

            if (table.equals("trainers")) {
                ResultSet rs = statement.executeQuery(
                        "SELECT COUNT(*) FROM trainings WHERE trainer_id = " + id);
                if (rs.next() && rs.getInt(1) > 0) {
                    rs.close();
                    statement.close();
                    connection.close();
                    return "ERROR: у тренера есть тренировки, сначала удалите их";
                }
                rs.close();
            }

            if (table.equals("clients")) {
                ResultSet rs = statement.executeQuery(
                        "SELECT COUNT(*) FROM payments WHERE client_id = " + id);
                if (rs.next() && rs.getInt(1) > 0) {
                    rs.close();
                    statement.close();
                    connection.close();
                    return "ERROR: у клиента есть оплаты, сначала удалите их";
                }
                rs.close();

                ResultSet rs2 = statement.executeQuery(
                        "SELECT COUNT(*) FROM subscriptions WHERE client_id = " + id);
                if (rs2.next() && rs2.getInt(1) > 0) {
                    rs2.close();
                    statement.close();
                    connection.close();
                    return "ERROR: у клиента есть абонементы, сначала удалите их";
                }
                rs2.close();
            }

            statement.execute("DELETE FROM " + table + " WHERE id = " + id);
            statement.close();
            connection.close();
            return "OK";
        } catch (Exception e) {
            System.out.println("Ошибка удаления: " + e.getMessage());
            return "ERROR";
        }
    }

    private static String getColumns(String table, Connection connection) throws Exception {
        Statement st = connection.createStatement();
        ResultSet rs = st.executeQuery("SELECT * FROM " + table + " WHERE 1=0");
        int columnCount = rs.getMetaData().getColumnCount();
        String columns = "";
        for (int i = 2; i <= columnCount; i++) {
            if (i > 2) columns = columns + ", ";
            columns = columns + rs.getMetaData().getColumnName(i);
        }
        rs.close();
        st.close();
        return columns;
    }
}