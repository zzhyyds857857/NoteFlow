package com.zzh.xiaohashu.user.relation.biz;


import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@MapperScan("com.zzh.xiaohashu.user.relation.biz.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.xiaohashu")
public class XiaohashuUserRelationBizApplication {
    public static void main(String[] args) {
        SpringApplication.run(XiaohashuUserRelationBizApplication.class, args);
    }
}
