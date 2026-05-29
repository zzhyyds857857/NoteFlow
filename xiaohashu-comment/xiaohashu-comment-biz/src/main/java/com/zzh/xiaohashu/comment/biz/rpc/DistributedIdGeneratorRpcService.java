package com.zzh.xiaohashu.comment.biz.rpc;

import com.zzh.xiaohashu.distributed.id.generator.api.DistributedIdGeneratorFeignApi;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * @author zzh
 * @description: 分布式 ID 生成服务
 * @date 2026/5/27 16:05
 */
@Component
public class DistributedIdGeneratorRpcService {
    @Resource
    private DistributedIdGeneratorFeignApi distributedIdGeneratorFeignApi;

    /**
     * 获取分布式 ID
     *
     * @return
     */
    public String generateCommentId(){
        return distributedIdGeneratorFeignApi.getSegmentId("leaf-segment-comment-id");
    }

}
