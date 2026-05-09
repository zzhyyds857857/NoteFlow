package com.zzh.xiaohashu.gateway.filter;

import cn.dev33.satoken.reactor.context.SaReactorSyncHolder;
import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * @Description: 添加用户ID到请求头
 * @Author: zzh
 * @Date: 2022/3/21 10:09
 */
@Slf4j
@Component
public class AddUserId2HeaderFilter implements GlobalFilter, Ordered { // 实现 Ordered

    /**
     * 请求头中，用户 ID 的键
     */
    private static final String HEADER_USER_ID = "userId";

    // ==========================================
    //优先级必须最高！！！
    // ==========================================
    @Override
    public int getOrder() {
        return -100; //优先级设为负数，确保在所有业务逻辑之前执行
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        log.info("==================> TokenConvertFilter 开始");

        //将请求上下文绑定到 Sa-Token
        SaReactorSyncHolder.setContext(exchange);//把当前的请求上下文（包含 Header、Cookie 等）“塞”给 Sa-Token


        try {
            //检查是否登录
            if (!StpUtil.isLogin()) {
                log.warn("## 用户未登录，直接放行");
                return chain.filter(exchange);
            }

            // 获取当前登录用户的 ID
            Long userId = StpUtil.getLoginIdAsLong();
            log.info("## 成功获取用户 ID: {}", userId);

            // 将 userId 添加到请求头
            ServerWebExchange newExchange = exchange.mutate()//WebFlux（异步）=网关 的请求对象是不可变的。要加 Header，必须通过 mutate() 创建一个新副本，把userId塞进 Header 里。
                    .request(builder -> builder.header(HEADER_USER_ID, String.valueOf(userId)))
                    .build();

            log.info("## 已添加 userId 到请求头: {}", userId);

            return chain.filter(newExchange);//带着新加的 Header 继续往下走，最终转发给微服务。

        } catch (Exception e) {
            log.error("## Sa-Token 处理异常: ", e);
            // 若没有登录，则直接放行
            return chain.filter(exchange);
        } finally {
            //清理上下文，防止内存泄漏 因为WebFlux线程是复用的
            SaReactorSyncHolder.clearContext();
        }
    }
}