package com.zzh.xiaohashu.auth;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
//启动类注解拆开等价三个注解：@Configuration：启动类就是配置类
//@ComponentScan：自动扫描当前包及子包下的 @Controller @Service @Component
//@EnableAutoConfiguration：开启自动装配核心
@EnableFeignClients(basePackages = "com.zzh.xiaohashu")
public class XiaohashuAuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(XiaohashuAuthApplication.class, args);
    }

}
