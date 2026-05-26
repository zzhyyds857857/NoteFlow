package com.zzh.xiaohashu.search.config;

import jakarta.annotation.Resource;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestHighLevelClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author zzh
 * @description 创建 Spring 容器管理的 ES 高级客户端 用来做增删改查、聚合、分页等所有操作
 * @date 2023/3/7
 */
@Configuration
public class ElasticsearchRestHighLevelClient {

    // 注入配置文件里的 ES 连接信息
    @Resource
    private ElasticsearchProperties elasticsearchProperties;

    // 常量：冒号，用来拆分 IP:端口
    private static final String COLON = ":";
    // 常量：协议 http
    private static final String HTTP = "http";


    @Bean
    public RestHighLevelClient restHighLevelClient() {
        // 从配置文件拿到地址
        String address = elasticsearchProperties.getAddress();

        // 按冒号 ： 分隔
        String[] addressArr = address.split(COLON);
        // IP 地址
        String host = addressArr[0];
        // 端口
        int port = Integer.parseInt(addressArr[1]);

        // 构建 ES 连接地址：http://IP:端口
        HttpHost httpHost = new HttpHost(host, port, HTTP);

        // 创建并返回 高级客户端
        return new RestHighLevelClient(RestClient.builder(httpHost));
    }
}
