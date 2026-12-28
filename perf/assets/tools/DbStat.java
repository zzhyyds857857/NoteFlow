import java.sql.*;

/**
 * 计数器工具。
 * reset                 清空 performance_schema 统计
 * count <table>         统计指定表 SELECT 次数
 * total                 统计 t_note_like 行数
 * watch <sec> [step]    每 step 秒打印一次 t_note_like 行数，用于看消费追平曲线
 */
public class DbStat {
    static final String HOST = System.getenv().getOrDefault("MYSQL_HOST", "127.0.0.1");
    static final String PORT = System.getenv().getOrDefault("MYSQL_PORT", "3306");
    static final String USER = System.getenv().getOrDefault("MYSQL_USER", "root");
    static final String PWD = System.getenv().getOrDefault("MYSQL_PASSWORD", "");
    static final String URL = "jdbc:mysql://" + HOST + ":" + PORT + "/noteflow?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";

    public static void main(String[] a) throws Exception {
        try (Connection c = DriverManager.getConnection(URL, USER, PWD)) {
            switch (a[0]) {
                case "reset" -> {
                    try (Statement s = c.createStatement()) {
                        s.execute("TRUNCATE performance_schema.events_statements_summary_by_digest");
                    }
                    System.out.println("reset ok");
                }
                case "count" -> {
                    try (PreparedStatement ps = c.prepareStatement(
                            "SELECT COALESCE(SUM(COUNT_STAR),0) FROM performance_schema.events_statements_summary_by_digest "
                          + "WHERE DIGEST_TEXT LIKE 'SELECT%' AND DIGEST_TEXT LIKE ?")) {
                        ps.setString(1, "%" + a[1] + "%");
                        try (ResultSet rs = ps.executeQuery()) {
                            rs.next();
                            System.out.println("select_count=" + rs.getLong(1));
                        }
                    }
                }
                case "total" -> System.out.println("rows=" + total(c));
                case "watch" -> {
                    int sec = Integer.parseInt(a[1]);
                    int step = a.length > 2 ? Integer.parseInt(a[2]) : 5;
                    long min = a.length > 3 ? Long.parseLong(a[3]) : 107;
                    long max = a.length > 4 ? Long.parseLong(a[4]) : 5106;
                    long start = System.currentTimeMillis();
                    for (int t = 0; t <= sec; t += step) {
                        System.out.printf("t=%3ds rows=%d%n", t, range(c, min, max));
                        Thread.sleep(step * 1000L);
                    }
                    System.out.println("elapsed=" + (System.currentTimeMillis() - start) / 1000 + "s");
                }
            }
        }
    }

    static long range(Connection c, long min, long max) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM t_note_like WHERE user_id BETWEEN ? AND ?")) {
            ps.setLong(1, min);
            ps.setLong(2, max);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    static long total(Connection c) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM t_note_like")) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
