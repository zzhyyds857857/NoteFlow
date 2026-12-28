package com.zzh.noteflow.search.canal;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.client.CanalConnectors;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.Objects;

/**
 * Canal 客户端（仅当 canal.enabled=true 时初始化）
 * @author zzh
 * @date 2023/10/23 16:09
 */
@Component
@ConditionalOnProperty(prefix = CanalProperties.PREFIX, name = "enabled", havingValue = "true")
@Slf4j
public class CanalClient implements DisposableBean {
    @Resource
    private CanalProperties canalProperties;

    private CanalConnector canalConnector;

    /**
     * 实例化 Canal 链接对象
     * @return
     */
    @Bean
    public CanalConnector getCanalConnector() {
        InetSocketAddress socketAddress = parseSocketAddress(canalProperties.getAddress());

        // 创建一个 CanalConnector 实例，连接到指定的 Canal 服务端
        canalConnector = CanalConnectors.newSingleConnector(
                socketAddress,
                canalProperties.getDestination(),
                canalProperties.getUsername(),
                canalProperties.getPassword());

        // 连接到 Canal 服务端
        canalConnector.connect();
        // 订阅 Canal 中的数据变化，指定要监听的数据库和表（可以使用表名、数据库名的通配符）
        canalConnector.subscribe(canalProperties.getSubscribe());
        // 客户端启动时，回滚到上一次成功消费的位点，保证重启不丢数据 防止 Canal 默认从最新位置消费，导致重启期间数据丢失
        canalConnector.rollback();
        log.info("==> Canal 客户端连接成功: address={}, destination={}, subscribe={}",
                canalProperties.getAddress(), canalProperties.getDestination(), canalProperties.getSubscribe());
        return canalConnector;
    }

    /**
     * 解析并校验 Canal 地址（host:port），避免缺省配置时直接触发 NPE 或数组越界
     */
    InetSocketAddress parseSocketAddress(String address) {
        if (StringUtils.isBlank(address)) {
            throw new IllegalStateException("Canal 已启用但未配置 canal.address（期望格式 host:port），请检查 application-dev.yml 或设置 canal.enabled=false");
        }
        String[] addressArr = address.trim().split(":");
        if (addressArr.length != 2 || StringUtils.isBlank(addressArr[0]) || StringUtils.isBlank(addressArr[1])) {
            throw new IllegalStateException("canal.address 格式不合法: " + address + "（期望格式 host:port）");
        }
        try {
            int port = Integer.parseInt(addressArr[1].trim());
            if (port <= 0 || port > 65535) {
                throw new IllegalStateException("canal.address 端口超出合法范围(1-65535): " + address);
            }
            return new InetSocketAddress(addressArr[0].trim(), port);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("canal.address 端口非数字: " + address, e);
        }
    }

    /**
     * 在 Spring 容器销毁时释放资源
     * @throws Exception
     */
    @Override
    public void destroy() throws Exception {
        if (Objects.nonNull(canalConnector)) {
            try {
                // 断开 canalConnector 与 Canal 服务的连接
                canalConnector.disconnect();
            } catch (Exception e) {
                log.warn("关闭 Canal 客户端连接异常: {}", e.getMessage());
            }
        }
    }
}
