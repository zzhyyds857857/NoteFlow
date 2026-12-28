package com.zzh.noteflow.gateway.filter;

import cn.dev33.satoken.reactor.context.SaReactorSyncHolder;
import cn.dev33.satoken.stp.StpUtil;
import com.zzh.framework.common.constant.GlobalConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关零信任身份头过滤器：
 * 1. 无条件剥离外部客户端伪造的 userId 请求头，防止未登录越权访问私密资源或已登录冒充他人（Header Spoofing / IDOR）；
 * 2. 仅当 Sa-Token 鉴权通过后，由网关覆写可信的登录用户 ID 透传给下游微服务。
 */
@Slf4j
@Component
@Order(-100)
public class AddUserId2HeaderFilter implements GlobalFilter {

    /**
     * 请求头中用户 ID 的键（与下游 HeaderUserId2ContextFilter 保持一致）
     */
    private static final String HEADER_USER_ID = GlobalConstants.USER_ID;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        log.debug("==> AddUserId2HeaderFilter 开始");

        // 零信任边界：无论是否登录或后续是否发生异常，先无条件清除外部传入的所有 userId 请求头
        ServerWebExchange sanitizedExchange = exchange.mutate()
                .request(builder -> builder.headers(headers -> headers.remove(HEADER_USER_ID)))
                .build();

        // 将请求上下文绑定到 Sa-Token
        SaReactorSyncHolder.setContext(exchange);
        try {
            Long userId = resolveLoginUserId();
            if (userId == null) {
                log.debug("## 用户未登录，已剥离外部 userId 请求头并放行");
                return chain.filter(sanitizedExchange);
            }

            log.debug("## 鉴权通过，写入可信 userId 到请求头: {}", userId);
            ServerWebExchange trustedExchange = sanitizedExchange.mutate()
                    .request(builder -> builder.headers(headers -> headers.set(HEADER_USER_ID, String.valueOf(userId))))
                    .build();

            return chain.filter(trustedExchange);
        } catch (Exception e) {
            log.error("## Sa-Token 解析异常，已剥离外部 userId 请求头并降级按未登录放行: ", e);
            return chain.filter(sanitizedExchange);
        } finally {
            // 清理上下文，防止 WebFlux 复用线程造成内存泄漏或上下文串扰
            SaReactorSyncHolder.clearContext();
        }
    }

    /**
     * 解析当前登录用户 ID（抽取为 package-private 便于零依赖单测覆写）
     */
    Long resolveLoginUserId() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        return StpUtil.getLoginIdAsLong();
    }
}