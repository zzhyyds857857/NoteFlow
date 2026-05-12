package com.zzh.xiaohashu.distributed.id.generator.biz.core;



public interface IDGen {
    com.zzh.xiaohashu.distributed.id.generator.biz.core.common.Result get(String key);
    boolean init();
}
