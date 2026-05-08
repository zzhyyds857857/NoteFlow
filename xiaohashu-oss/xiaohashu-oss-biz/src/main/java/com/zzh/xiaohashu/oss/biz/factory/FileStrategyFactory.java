package com.zzh.xiaohashu.oss.biz.factory;

import com.zzh.framework.common.exception.BizException;
import com.zzh.xiaohashu.oss.biz.enums.ResponseCodeEnum;
import com.zzh.xiaohashu.oss.biz.strategy.FileStrategy;
import com.zzh.xiaohashu.oss.biz.strategy.impl.AliyunOSSFileStrategy;
import com.zzh.xiaohashu.oss.biz.strategy.impl.MinioFileStrategy;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RefreshScope//配合配置中心，实现配置修改后不重启服务，动态刷新 @Value 注入的配置属性值
public class FileStrategyFactory {

    @Value("${storage.type}")
    //读取配置文件中的 storage.type ，根据不同类型，初始化不同的策略实现类，并注入到 Spring 容器中。
    private String strategyType;

    @Bean
    public FileStrategy getFileStrategy() {
        if (StringUtils.equals(strategyType, "minio")) {
            return new MinioFileStrategy();//将这个返回的对象注册到容器中，类型为FileStrategy
        } else if (StringUtils.equals(strategyType, "aliyun")) {
            return new AliyunOSSFileStrategy();
        }

        throw new BizException(ResponseCodeEnum.FILE_TYPE_NOT_ALLOWED);
    }
}
