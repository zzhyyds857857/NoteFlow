package com.zzh.xiaohashu.auth.sms;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * @Description: 阿里云短信服务配置
 * @Author: zzh
 * @Date: 2022/3/21 10:07
 */
@ConfigurationProperties(prefix = "aliyun") // 绑定 aliyun 开头的配置属性
@Component // 注册为 Spring Bean
@Data
public class AliyunAccessKeyProperties {
    private String accessKeyId; // 自动映射 aliyun.accessKeyId
    private String accessKeySecret; // 自动映射 aliyun.accessKeySecret
}
