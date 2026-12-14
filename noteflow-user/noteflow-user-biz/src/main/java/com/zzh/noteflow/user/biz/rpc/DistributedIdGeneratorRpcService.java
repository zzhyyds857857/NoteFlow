package com.zzh.noteflow.user.biz.rpc;

import com.zzh.noteflow.distributed.id.generator.api.DistributedIdGeneratorFeignApi;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * @author zzh
 * @description: 分布式 ID 生成服务 RPC 服务
 * @date 2023/10/31 17:05
 */
@Component
public class DistributedIdGeneratorRpcService {

    @Resource
    private DistributedIdGeneratorFeignApi distributedIdGeneratorFeignApi;

    /**
     * Leaf 号段模式：NoteFlow ID 业务标识
     */
    private static final String BIZ_TAG_NOTEFLOW_ID = "leaf-segment-noteflow-id";

    /**
     * 调用分布式 ID 生成服务生成NoteFlow ID
     *
     * @return
     */
    public String getNoteflowId() {
        return distributedIdGeneratorFeignApi.getSegmentId(BIZ_TAG_NOTEFLOW_ID);
    }

    /**
     * Leaf 号段模式：用户 ID 业务标识
     */
    private static final String BIZ_TAG_USER_ID = "leaf-segment-user-id";


    /**
     * 调用分布式 ID 生成服务用户 ID
     *
     * @return
     */
    public String getUserId() {
        return distributedIdGeneratorFeignApi.getSegmentId(BIZ_TAG_USER_ID);
    }
}
