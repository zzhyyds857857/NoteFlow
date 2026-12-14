package com.zzh.noteflow.data.align;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@MapperScan("com.zzh.noteflow.data.align.domain.mapper")
@EnableFeignClients(basePackages = "com.zzh.noteflow")
public class NoteflowDataAlignApplication {

    public static void main(String[] args) {
        SpringApplication.run(NoteflowDataAlignApplication.class, args);
    }

}
