package com.zzh.noteflow.distributed.id.generator.biz.core.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PropertyFactory {
    private static final Logger logger = LoggerFactory.getLogger(PropertyFactory.class);
    private static final String DEFAULT_PROPERTIES_FILE = "leaf.properties";
    private static final String LOCAL_OVERRIDE_PROPERTIES_FILE = "leaf-dev.properties";
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\$\\{([^}:]+)(?::([^}]*))?}");

    private static final Properties prop = loadDefaultProperties();

    private static Properties loadDefaultProperties() {
        ClassLoader classLoader = PropertyFactory.class.getClassLoader();
        try (InputStream baseStream = classLoader.getResourceAsStream(DEFAULT_PROPERTIES_FILE);
             InputStream overrideStream = classLoader.getResourceAsStream(LOCAL_OVERRIDE_PROPERTIES_FILE)) {
            return loadProperties(baseStream, overrideStream, System::getProperty, System::getenv);
        } catch (IOException e) {
            logger.warn("Load Properties Ex", e);
            return new Properties();
        }
    }

    /**
     * 加载基础配置与可选本地覆盖配置，并解析 ${KEY:defaultValue} 占位符。
     * 占位符优先级：JVM 系统属性 (-D) > 操作系统环境变量 > 默认值。
     */
    static Properties loadProperties(InputStream baseStream,
                                     InputStream overrideStream,
                                     UnaryOperator<String> systemPropertyLookup,
                                     UnaryOperator<String> envLookup) throws IOException {
        Properties merged = new Properties();
        if (baseStream != null) {
            merged.load(baseStream);
        }
        if (overrideStream != null) {
            merged.load(overrideStream);
        }

        Properties resolved = new Properties();
        for (String name : merged.stringPropertyNames()) {
            String rawValue = merged.getProperty(name);
            resolved.setProperty(name, resolvePlaceholders(rawValue, systemPropertyLookup, envLookup));
        }
        return resolved;
    }

    static String resolvePlaceholders(String rawValue,
                                      UnaryOperator<String> systemPropertyLookup,
                                      UnaryOperator<String> envLookup) {
        if (rawValue == null || !rawValue.contains("${")) {
            return rawValue;
        }
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(rawValue);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String key = matcher.group(1);
            String defaultValue = matcher.group(2);
            String value = systemPropertyLookup.apply(key);
            if (value == null) {
                value = envLookup.apply(key);
            }
            if (value == null) {
                value = defaultValue != null ? defaultValue : "";
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    public static Properties getProperties() {
        return prop;
    }
}
