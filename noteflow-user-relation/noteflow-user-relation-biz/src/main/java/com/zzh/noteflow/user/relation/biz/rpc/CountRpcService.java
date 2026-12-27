package com.zzh.noteflow.user.relation.biz.rpc;

import cn.hutool.core.collection.CollUtil;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.count.api.CountFeignApi;
import com.zzh.noteflow.count.dto.FindUserCountsByIdsReqDTO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 计数服务 RPC 封装
 */
@Component
public class CountRpcService {

    @Resource
    private CountFeignApi countFeignApi;

    /**
     * 批量查询用户维度计数数据（笔记数、粉丝数等）
     *
     * @param userIds 用户 ID 集合
     * @return 用户计数 VO 列表
     */
    public List<FindUserCountsByIdRspVO> findUsersCountByIds(List<Long> userIds) {
        if (CollUtil.isEmpty(userIds)) {
            return Collections.emptyList();
        }
        FindUserCountsByIdsReqDTO reqDTO = FindUserCountsByIdsReqDTO.builder()
                .userIds(userIds)
                .build();
        Response<List<FindUserCountsByIdRspVO>> response = countFeignApi.findUsersCount(reqDTO);
        if (Objects.isNull(response) || !response.isSuccess() || CollUtil.isEmpty(response.getData())) {
            return Collections.emptyList();
        }
        return response.getData();
    }
}
