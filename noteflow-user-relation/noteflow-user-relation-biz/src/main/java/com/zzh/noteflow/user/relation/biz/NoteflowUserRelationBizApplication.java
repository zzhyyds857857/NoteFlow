package com.zzh.noteflow.user.relation.biz;


import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@MapperScan("com.zzh.noteflow.user.relation.biz.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.noteflow")
public class NoteflowUserRelationBizApplication {
    public static void main(String[] args) {
        SpringApplication.run(NoteflowUserRelationBizApplication.class, args);
    }
}
