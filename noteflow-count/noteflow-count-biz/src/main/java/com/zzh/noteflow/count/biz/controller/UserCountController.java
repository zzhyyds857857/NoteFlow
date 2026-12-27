package com.zzh.noteflow.count.biz.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.biz.service.UserCountService;
import com.zzh.noteflow.count.dto.FindUserCountsByIdReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdsReqDTO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;

import java.util.List;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/count")
@Slf4j
public class UserCountController {

    @Resource
    private UserCountService userCountService;

    @PostMapping(value = "/user/data")
    @ApiOperationLog(description = "获取用户计数数据")
    @SentinelResource(value = "findUserCountData4Controller", blockHandler = "controllerBlockHandler")
    public Response<FindUserCountsByIdRspVO> findUserCountData(@Validated @RequestBody FindUserCountsByIdReqDTO findUserCountsByIdReqDTO) {
        return userCountService.findUserCountData(findUserCountsByIdReqDTO);
    }

    @PostMapping(value = "/users/data")
    @ApiOperationLog(description = "批量获取用户计数数据")
    public Response<List<FindUserCountsByIdRspVO>> findUsersCountData(@Validated @RequestBody FindUserCountsByIdsReqDTO findUserCountsByIdsReqDTO) {
        return userCountService.findUsersCountData(findUserCountsByIdsReqDTO);
    }

    /**
     * blockHandler 函数，原方法调用被限流/降级/系统保护的时候调用
     * 注意, 需要包含限流方法的所有参数，和 BlockException 参数
     * @param findUserCountsByIdReqDTO
     * @param blockException
     */
    public Response<FindUserCountsByIdRspVO> controllerBlockHandler(FindUserCountsByIdReqDTO findUserCountsByIdReqDTO, BlockException blockException) {
        log.warn("## /count/user/count 接口被限流: {}", JsonUtils.toJsonString(findUserCountsByIdReqDTO));

        return Response.success(FindUserCountsByIdRspVO.builder()
                .userId(findUserCountsByIdReqDTO.getUserId())
                .collectTotal(0L)
                .fansTotal(0L)
                .followingTotal(0L)
                .likeTotal(0L)
                .noteTotal(0L)
                .build());
    }
}
