package com.zzh.noteflow.user.relation.biz;


import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@MapperScan("com.zzh.noteflow.user.relation.biz.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.noteflow")
@ComponentScan({"com.zzh.noteflow.user.relation.biz", "com.zzh.noteflow.count"})
public class NoteflowUserRelationBizApplication {
    public static void main(String[] args) {
        SpringApplication.run(NoteflowUserRelationBizApplication.class, args);
    }
}
