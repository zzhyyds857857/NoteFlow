import java.sql.*;
public class Clean {
    public static void main(String[] a) throws Exception {
        String url = "jdbc:mysql://192.168.100.128:3307/xiaohashu?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        try (Connection c = DriverManager.getConnection(url, "root", "<REDACTED_MYSQL_PASSWORD>")) {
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
