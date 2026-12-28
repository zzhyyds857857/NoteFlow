import java.sql.*;
public class Clean {
    public static void main(String[] a) throws Exception {
        String host = System.getenv().getOrDefault("MYSQL_HOST", "127.0.0.1");
        String port = System.getenv().getOrDefault("MYSQL_PORT", "3306");
        String user = System.getenv().getOrDefault("MYSQL_USER", "root");
        String pwd = System.getenv().getOrDefault("MYSQL_PASSWORD", "");
        String url = "jdbc:mysql://" + host + ":" + port + "/noteflow?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        try (Connection c = DriverManager.getConnection(url, user, pwd)) {
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM t_note WHERE id BETWEEN 2100000000000000001 AND 2100000000000000300")) {
                rs.next(); System.out.println("造数笔记行数(删除前): " + rs.getInt(1));
            }
            try (Statement s = c.createStatement()) {
                int n = s.executeUpdate("DELETE FROM t_note WHERE id BETWEEN 2100000000000000001 AND 2100000000000000300");
                System.out.println("已删除: " + n);
            }
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM t_note WHERE status=1 AND visible=0")) {
                rs.next(); System.out.println("恢复后可查询笔记数(status=1,visible=0): " + rs.getInt(1));
            }
        }
    }
}
