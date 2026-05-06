package com.zzh.xiaohashu.gateway.filter;

import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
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
public class AddUserId2HeaderFilter implements GlobalFilter {//这是一个全局过滤器接口，会对所有通过网关的请求生效

    /**
     * 请求头中，用户 ID 的键
     */
    private static final String HEADER_USER_ID = "userId";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        //表示当前的 HTTP 请求和响应的上下文，包括请求头、请求体、响应头、响应体等信息。可以通过它来获取和修改请求和响应
        //代表网关过滤器链，通过调用 chain.filter(exchange) 方法可以将请求传递给下一个过滤器进行处理。
        log.info("==================> TokenConvertFilter");

        // 用户 ID
        Long userId=null;
        try {
            // 获取当前登录用户的 ID
            userId = StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            // 若没有登录，则直接放行
            return chain.filter(exchange);
        }

        log.info("## 当前登录的用户 ID: {}", userId);
        Long finalUserId = userId;//等价于 final
        //局部变量在栈，方法结束就销毁Lambda 在堆，可能延后/异步执行
        //Java会把局部变量拷贝给Lambda 为了防止拷贝值与原值不一致，强制要求变量不可变
        //所以必须是 final 或 effectively final

        ServerWebExchange newExchange = exchange.mutate()//创建一个ServerWebExchange.Builder对象 基于当前的 exchange进行复制 可以在Builder上进行各种修改
                .request(builder -> builder.header(HEADER_USER_ID, String.valueOf(finalUserId))) // 将用户 ID 设置到请求头中
                //修改请求 这是一个Lambda 表达式，接收一个RequestDecorator类型的builder参数 添加请求头 Key "userId" Value 用户ID转换成的字符串
                .build();

        // 将请求传递给过滤器链中的下一个过滤器进行处理。没有对请求进行任何修改。
        return chain.filter(newExchange);
        //下游服务可以通过请求头获取 userId
    }
}
