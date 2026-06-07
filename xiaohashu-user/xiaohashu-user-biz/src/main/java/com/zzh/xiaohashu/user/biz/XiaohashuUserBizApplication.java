package com.zzh.xiaohashu.user.biz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@MapperScan("com.zzh.xiaohashu.user.biz.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.xiaohashu")
@ComponentScan({"com.zzh.xiaohashu.user.biz", "com.zzh.xiaohashu.count"}) //  多模块扫描
public class XiaohashuUserBizApplication {

    public static void main(String[] args) {
        SpringApplication.run(XiaohashuUserBizApplication.class, args);
    }

}
