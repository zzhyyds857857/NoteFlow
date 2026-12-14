package com.zzh.noteflow.note.biz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@MapperScan("com.zzh.noteflow.note.biz.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.noteflow")
public class NoteflowNoteBizApplication {

    public static void main(String[] args) {
        SpringApplication.run(NoteflowNoteBizApplication.class, args);
    }

}
