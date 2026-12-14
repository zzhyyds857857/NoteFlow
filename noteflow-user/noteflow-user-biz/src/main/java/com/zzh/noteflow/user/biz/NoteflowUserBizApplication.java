package com.zzh.noteflow.user.biz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@MapperScan("com.zzh.noteflow.user.biz.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.noteflow")
@ComponentScan({"com.zzh.noteflow.user.biz", "com.zzh.noteflow.count"}) //  多模块扫描
public class NoteflowUserBizApplication {

    public static void main(String[] args) {
        SpringApplication.run(NoteflowUserBizApplication.class, args);
    }

}
