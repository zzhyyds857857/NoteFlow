package com.zzh.noteflow.note.biz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@MapperScan("com.zzh.noteflow.note.biz.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.noteflow")
@ComponentScan({"com.zzh.noteflow.note.biz", "com.zzh.noteflow.count"}) // 扫描计数服务 Feign Fallback Bean
public class NoteflowNoteBizApplication {

    public static void main(String[] args) {
        SpringApplication.run(NoteflowNoteBizApplication.class, args);
    }

}
