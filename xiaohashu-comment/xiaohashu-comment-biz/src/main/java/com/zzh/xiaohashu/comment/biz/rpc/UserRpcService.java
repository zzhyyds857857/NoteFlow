package com.zzh.xiaohashu.comment.biz.rpc;

import cn.hutool.core.collection.CollUtil;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.api.UserFeignApi;
import com.zzh.xiaohashu.user.dto.req.FindUsersByIdsReqDTO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByIdRspVO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
public class UserRpcService {
    @Resource
    private UserFeignApi userFeignApi;

    /**
     * 根据用户 ID 集合 批量查询用户信息
     *
     * @param userIds 用户 ID 集合
     * @return 用户信息
     */
    public List<FindUserByIdRspVO> findByIds(List<Long> userIds){
        if(CollUtil.isEmpty(userIds)){
            return  null;
        }

        FindUsersByIdsReqDTO findUsersByIdsReqDTO = new FindUsersByIdsReqDTO();
        // 去重, 并设置用户 ID 集合
        findUsersByIdsReqDTO.setIds(userIds.stream().distinct().collect(Collectors.toList()));

        Response<List<FindUserByIdRspVO>> response = userFeignApi.findByIds(findUsersByIdsReqDTO);

        if (!response.isSuccess() || Objects.isNull(response.getData()) || CollUtil.isEmpty(response.getData())) {
            return null;
        }

        return response.getData();
    }
}
