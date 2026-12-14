import java.sql.*;
public class DbCount {
    public static void main(String[] a) throws Exception {
        String url = "jdbc:mysql://192.168.100.128:3307/xiaohashu?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true";
        try (Connection c = DriverManager.getConnection(url, "root", "<REDACTED_MYSQL_PASSWORD>")) {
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
