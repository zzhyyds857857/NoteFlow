package com.zzh.xiaohashu.kv.api;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.kv.constant.ApiConstants;
import com.zzh.xiaohashu.kv.dto.req.*;
import com.zzh.xiaohashu.kv.dto.rsp.FindCommentContentRspVO;
import com.zzh.xiaohashu.kv.dto.rsp.FindNoteContentRspVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * @author zzh
 * @description K-V 键值存储 Feign 接口
 * @date 2023/10/23 10:07
 */
@FeignClient(name = ApiConstants.SERVICE_NAME)
public interface KeyValueFeignApi {
    String PREFIX = "/kv";

    @PostMapping(PREFIX + "/note/content/add")
    Response<Void> addNoteContent(@RequestBody AddNoteContentReqDTO addNoteContentReqDTO);

    @PostMapping(PREFIX + "/note/content/find")
    Response<FindNoteContentRspVO> findNoteContent(@RequestBody FindNoteContentReqDTO findNoteContentReqDTO);

    @PostMapping(value = PREFIX + "/note/content/delete")
    Response<?> deleteNoteContent(@RequestBody DeleteNoteContentReqDTO deleteNoteContentReqDTO);

    @PostMapping(value = PREFIX + "/comment/content/batchAdd")
    Response<?> batchAddCommentContent(@RequestBody BatchAddCommentContentReqDTO batchAddCommentContentReqDTO);

    @PostMapping(value = PREFIX + "/comment/content/batchFind")
    Response<List<FindCommentContentRspVO>> batchFindCommentContent(@RequestBody BatchFindCommentContentReqDTO batchFindCommentContentReqDTO);

    @PostMapping(value = PREFIX + "/comment/content/delete")
    Response<?> deleteCommentContent(@RequestBody DeleteCommentContentReqDTO deleteCommentContentReqDTO);
}
