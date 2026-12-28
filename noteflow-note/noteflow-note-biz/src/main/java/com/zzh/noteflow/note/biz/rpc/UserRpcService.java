package com.zzh.noteflow.note.biz.rpc;

import cn.hutool.core.collection.CollUtil;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.user.api.UserFeignApi;
import com.zzh.noteflow.user.dto.req.FindUserByIdReqDTO;
import com.zzh.noteflow.user.dto.req.FindUsersByIdsReqDTO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Component
public class UserRpcService {
    @Resource
    private UserFeignApi userFeignApi;

    /**
     * 根据用户 ID 查询用户信息
     *
     * @param userId 用户 ID
     * @return 用户信息
     */
    public FindUserByIdRspVO findById(Long userId) {
        FindUserByIdReqDTO findUserByIdReqDTO = new FindUserByIdReqDTO();
        findUserByIdReqDTO.setId(userId);

        Response<FindUserByIdRspVO> response = userFeignApi.findById(findUserByIdReqDTO);

        if (Objects.isNull(response) || !response.isSuccess()) {
            return null;
        }
        return response.getData();
    }

    /**
     * 批量查询用户信息
     *
     * @param userIds 用户 ID 集合
     * @return 用户信息列表
     */
    public List<FindUserByIdRspVO> findByIds(List<Long> userIds) {
        if (CollUtil.isEmpty(userIds)) {
            return Collections.emptyList();
        }
        FindUsersByIdsReqDTO reqDTO = new FindUsersByIdsReqDTO();
        reqDTO.setIds(userIds);

        Response<List<FindUserByIdRspVO>> response = userFeignApi.findByIds(reqDTO);
        if (Objects.isNull(response) || !response.isSuccess() || Objects.isNull(response.getData())) {
            return Collections.emptyList();
        }
        return response.getData();
    }
}
