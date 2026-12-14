package com.zzh.noteflow.comment.biz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.zzh.noteflow.comment.biz.domain.mapper")
@EnableRetry // 启用 Spring Retry
@EnableFeignClients(basePackages = "com.zzh.noteflow")
@EnableScheduling // 启用定时任务
public class NoteflowCommentBizApplication {

    public static void main(String[] args) {
        SpringApplication.run(NoteflowCommentBizApplication.class, args);
    }

}

