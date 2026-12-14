import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

/**
 * 一次性造数工具：执行 perf/seed/note-seed.sql 到 MySQL。
 * 用法：java -cp <mysql-connector-j.jar> Seed.java note-seed.sql <root密码>
 */
public class Seed {
    public static void main(String[] args) throws Exception {
        String sql = new String(Files.readAllBytes(Paths.get(args[0])), "UTF-8");
        String pwd = args.length > 1 ? args[1] : "";
        String url = "jdbc:mysql://192.168.100.128:3307/xiaohashu"
                + "?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai";
        try (Connection c = DriverManager.getConnection(url, "root", pwd)) {
            for (String stmt : sql.split(";\\s*\\n")) {
                String s = stmt.trim();
                if (s.isEmpty()) continue;
                try (Statement st = c.createStatement()) {
                    int n = st.executeUpdate(s);
                    System.out.println("OK 影响 " + n + " 行 <- " + s.substring(0, Math.min(50, s.length())).replaceAll("\\s+", " "));
                }
            }
            try (Statement st = c.createStatement();
                 var rs = st.executeQuery("SELECT COUNT(*) FROM t_note WHERE status=1 AND visible=0")) {
                rs.next();
                System.out.println("当前可查询笔记数(status=1,visible=0): " + rs.getInt(1));
            }
        }
    }
}
