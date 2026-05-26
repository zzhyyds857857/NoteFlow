package com.zzh.xiaohashu.search.service;

import org.springframework.http.ResponseEntity;

/**
 * @author zzh
 * @date 2021/12/9
 * @description: 拓展词典
 */
public interface ExtDictService {

    /**
     * 获取热更新词典
     * @return
     */
    ResponseEntity<String> getHotUpdateExtDict();

    /**
     * 获取热更新停用词典
     * @return
     */
    ResponseEntity<String> getHotUpdateExtStopwords();
}
