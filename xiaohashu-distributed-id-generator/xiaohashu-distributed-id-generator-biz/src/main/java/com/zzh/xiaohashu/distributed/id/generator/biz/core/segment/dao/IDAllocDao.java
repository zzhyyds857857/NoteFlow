package com.zzh.xiaohashu.distributed.id.generator.biz.core.segment.dao;



import com.zzh.xiaohashu.distributed.id.generator.biz.core.segment.model.LeafAlloc;

import java.util.List;

public interface IDAllocDao {
     List<com.zzh.xiaohashu.distributed.id.generator.biz.core.segment.model.LeafAlloc> getAllLeafAllocs();
     com.zzh.xiaohashu.distributed.id.generator.biz.core.segment.model.LeafAlloc updateMaxIdAndGetLeafAlloc(String tag);
     LeafAlloc updateMaxIdByCustomStepAndGetLeafAlloc(LeafAlloc leafAlloc);
     List<String> getAllTags();
}
