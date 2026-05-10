package com.zzh.xiaohashu.oss.api;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.oss.constant.ApiConstants;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@FeignClient(name = ApiConstants.SERVICE_NAME)//是用来标记这个接口是一个 Feign 客户端的注解。
// 指定了这个 Feign 客户端所调用的服务名称。这个名称通常是在注册中心（如 Eureka 或 Nacos）中注册的服务名称。
public interface FileFeignApi {
    String PREFIX = "/file";//定义了一个前缀常量，用于接口中 URI 的路径前缀

    @PostMapping(value = PREFIX + "/upload",consumes = MediaType.MULTIPART_FORM_DATA_VALUE)//注解标记这个方法将发送一个HTTP POST请求 路径是 "/file/upload"
    Response<?> uploadFile(@RequestPart(value = "file")MultipartFile file);//接收 文件 + JSON 数据 的混合请求
}
