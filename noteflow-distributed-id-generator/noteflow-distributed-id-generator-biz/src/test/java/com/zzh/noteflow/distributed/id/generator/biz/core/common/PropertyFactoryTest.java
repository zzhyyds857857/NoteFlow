package com.zzh.noteflow.distributed.id.generator.biz.core.common;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PropertyFactoryTest {

    @Test
    void loadProperties_shouldResolveDefaultsAndEnvAndSystemPropertyPriority() throws Exception {
        String base = """
                leaf.jdbc.url=${LEAF_JDBC_URL:jdbc:mysql://127.0.0.1:3306/leaf}
                leaf.jdbc.username=${LEAF_JDBC_USERNAME:root}
                leaf.jdbc.password=${LEAF_JDBC_PASSWORD:}
                leaf.snowflake.port=${LEAF_SNOWFLAKE_PORT:8080}
                """;
        Map<String, String> sysProps = Map.of("LEAF_JDBC_USERNAME", "sys_user");
        Map<String, String> env = Map.of(
                "LEAF_JDBC_USERNAME", "env_user",
                "LEAF_JDBC_PASSWORD", "env_secret"
        );

        Properties resolved = PropertyFactory.loadProperties(
                new ByteArrayInputStream(base.getBytes(StandardCharsets.UTF_8)),
                null,
                sysProps::get,
                env::get
        );

        assertEquals("jdbc:mysql://127.0.0.1:3306/leaf", resolved.getProperty("leaf.jdbc.url"));
        assertEquals("sys_user", resolved.getProperty("leaf.jdbc.username"));
        assertEquals("env_secret", resolved.getProperty("leaf.jdbc.password"));
        assertEquals("8080", resolved.getProperty("leaf.snowflake.port"));
    }

    @Test
    void loadProperties_shouldAllowLocalOverrideFileToOverrideBaseValues() throws Exception {
        String base = """
                leaf.jdbc.url=${LEAF_JDBC_URL:jdbc:mysql://127.0.0.1:3306/leaf}
                leaf.jdbc.password=${LEAF_JDBC_PASSWORD:}
                leaf.snowflake.zk.address=${LEAF_SNOWFLAKE_ZK_ADDRESS:127.0.0.1:2181}
                """;
        String localOverride = """
                leaf.jdbc.url=jdbc:mysql://10.0.0.5:3307/leaf
                leaf.jdbc.password=local_pass
                """;

        Properties resolved = PropertyFactory.loadProperties(
                new ByteArrayInputStream(base.getBytes(StandardCharsets.UTF_8)),
                new ByteArrayInputStream(localOverride.getBytes(StandardCharsets.UTF_8)),
                k -> null,
                k -> null
        );

        assertEquals("jdbc:mysql://10.0.0.5:3307/leaf", resolved.getProperty("leaf.jdbc.url"));
        assertEquals("local_pass", resolved.getProperty("leaf.jdbc.password"));
        assertEquals("127.0.0.1:2181", resolved.getProperty("leaf.snowflake.zk.address"));
    }
}
