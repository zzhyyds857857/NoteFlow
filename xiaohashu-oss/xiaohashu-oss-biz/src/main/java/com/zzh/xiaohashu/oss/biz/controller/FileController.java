package com.zzh.xiaohashu.oss.biz.controller;

import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.oss.biz.service.FileService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/file")
@Slf4j
public class FileController {
    @Resource
    private FileService fileService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)//指定请求头中Content-Type的类型只接收 Content-Type:multipart/form-data的请求
    public Response<?> uploadFile(@RequestPart(value = "file") MultipartFile file) {//指定从multipart/form-data请求中提取名称为 "file" 的部分 MultipartFile：Spring提供的接口，用于表示上传的文件
        log.info("当前用户 ID: {}", LoginUserContextHolder.getUserId());
        return fileService.uploadFile(file);
    }
}
