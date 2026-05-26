package com.zzh.xiaohashu.search.controller;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.xiaohashu.search.service.ExtDictService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author zzh
 * @description 热更新拓展词典
 * @date 2023/10/23 16:09
 */
@RestController
@RequestMapping("/search")
@Slf4j
public class ExtDictController {

    @Resource
    private ExtDictService extDictService;

    @GetMapping("/ext/dict")
    @ApiOperationLog(description = "热更新词典")
    public ResponseEntity<String> extDict() {
        return extDictService.getHotUpdateExtDict();
    }

    @GetMapping("/ext/stopwords")
    @ApiOperationLog(description = "停用词词典")
    public ResponseEntity<String> getStopwords() {
        return extDictService.getHotUpdateExtStopwords();
    }
}
