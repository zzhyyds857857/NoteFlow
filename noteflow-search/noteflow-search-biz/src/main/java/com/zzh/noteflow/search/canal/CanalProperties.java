package com.zzh.noteflow.search.canal;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * @author zzh
 * @description: Canal 配置读取
 * @date 2022/3/21
 */
@ConfigurationProperties(prefix = CanalProperties.PREFIX)
@Component
@Data
public class CanalProperties {

    public static final String PREFIX = "canal";

    /**
     * 是否启用 Canal 增量同步（默认关闭，联调时显式开启）
     */
    private boolean enabled = false;

    /**
     * Canal 链接地址（格式 host:port）
     */
    private String address;

    /**
     * 数据目标
     */
    private String destination;

    /**
     * 用户名
     */
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 订阅规则
     */
    private String subscribe;

    /**
     * 一批次拉取数据量，默认 1000 条
     */
    private int batchSize = 1000;

    /**
     * 断线重连退避间隔（毫秒），默认 3000ms
     */
    private long reconnectIntervalMs = 3000L;
}
