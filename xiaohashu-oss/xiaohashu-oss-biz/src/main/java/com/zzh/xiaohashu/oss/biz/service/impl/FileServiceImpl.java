package com.zzh.xiaohashu.oss.biz.service.impl;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.oss.biz.service.FileService;
import com.zzh.xiaohashu.oss.biz.strategy.FileStrategy;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileServiceImpl implements FileService {
    @Resource
    private FileStrategy fileStrategy;// Spring 容器管理的是对象实例 实际注入的是具体实现类的实例 用接口类型引用具体实现对象
    //发现需要注入一个类型为 FileStrategy 的 Bean
    //在容器中查找所有与 FileStrategy 兼容的 Bean
    //找到由 getFileStrategy() 方法创建的 Bean（实际是某个具体实现类的实例）
    //将该 Bean 的引用赋值给 fileStrategy 字段

    private static final String BUCKET_NAME = "xiaohashu";

    @Override
    public Response<?> uploadFile(MultipartFile file) {
        // 上传文件
        String url = fileStrategy.uploadFile(file, BUCKET_NAME);

        return Response.success(url);
    }
    //1. 应用启动
    //   ↓
    //2. Spring 扫描 @Configuration 类
    //   ↓
    //3. FileStrategyFactory.getFileStrategy() 被调用
    //   ↓
    //4. 读取配置文件 storage.type
    //   ↓
    //5. 根据类型创建对应的策略实例并注册为 Bean
    //   ↓
    //6. FileServiceImpl 注入该策略 Bean
    //   ↓
    //7. 用户请求上传文件
    //   ↓
    //8. Controller → Service → Strategy 执行上传
}
