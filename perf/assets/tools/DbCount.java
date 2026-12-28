import java.sql.*;
public class DbCount {
    public static void main(String[] a) throws Exception {
        String host = System.getenv().getOrDefault("MYSQL_HOST", "127.0.0.1");
        String port = System.getenv().getOrDefault("MYSQL_PORT", "3306");
        String user = System.getenv().getOrDefault("MYSQL_USER", "root");
        String pwd = System.getenv().getOrDefault("MYSQL_PASSWORD", "");
        String url = "jdbc:mysql://" + host + ":" + port + "/noteflow?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true";
        try (Connection c = DriverManager.getConnection(url, user, pwd)) {
            if (a.length > 0 && a[0].equals("reset")) {
                try (Statement s = c.createStatement()) {
                    s.execute("TRUNCATE performance_schema.events_statements_summary_by_digest");
                }
                System.out.println("reset ok");
            } else {
                try (Statement s = c.createStatement();
                     ResultSet rs = s.executeQuery("SELECT COALESCE(SUM(COUNT_STAR),0) FROM performance_schema.events_statements_summary_by_digest WHERE DIGEST_TEXT LIKE 'SELECT%' AND DIGEST_TEXT LIKE '%t_note%'")) {
                    rs.next();
                    System.out.println("note_select=" + rs.getLong(1));
                }
            }
        }
    }
}
