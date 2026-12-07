import java.sql.*;

/** 简易 SQL 工具：SELECT 打印结果；其它语句执行并打印影响行数。用法：Q "SQL" */
public class Q {
    public static void main(String[] a) throws Exception {
        String url = "jdbc:mysql://192.168.100.128:3307/xiaohashu?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        try (Connection c = DriverManager.getConnection(url, "root", "<REDACTED_MYSQL_PASSWORD>");
             Statement s = c.createStatement()) {
            String sql = a[0].trim();
            if (sql.toUpperCase().startsWith("SELECT")) {
                try (ResultSet rs = s.executeQuery(sql)) {
                    ResultSetMetaData m = rs.getMetaData();
                    int rows = 0;
                    while (rs.next()) {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 1; i <= m.getColumnCount(); i++) {
                            sb.append(m.getColumnLabel(i)).append("=").append(rs.getString(i)).append(" ");
                        }
                        System.out.println(sb.toString().trim());
                        rows++;
                    }
                    if (rows == 0) System.out.println("(0 rows)");
                }
            } else {
                System.out.println("affected=" + s.executeUpdate(sql));
            }
        }
    }
}
