package com.zzh.xiaohashu.note.biz.rpc;

import cn.hutool.core.collection.CollUtil;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.count.api.CountFeignApi;
import com.zzh.xiaohashu.count.dto.FindNoteCountsByIdsReqDTO;
import com.zzh.xiaohashu.count.vo.FindNoteCountsByIdRspVO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * @author zzh
 * @description 计数服务
 * @date 2021/1/27
 */
@Component
public class CountRpcService {
    @Resource
    private CountFeignApi countFeignApi;

    /**
     * 批量查询笔记计数
     *
     * @param noteIds
     * @return
     */
    public List<FindNoteCountsByIdRspVO> findByNoteIds(List<Long> noteIds){
        FindNoteCountsByIdsReqDTO findNoteCountsByIdsReqDTO = new FindNoteCountsByIdsReqDTO();
        findNoteCountsByIdsReqDTO.setNoteIds(noteIds);

        Response<List<FindNoteCountsByIdRspVO>> response = countFeignApi.findNotesCount(findNoteCountsByIdsReqDTO);

        if (!response.isSuccess() || Objects.isNull(response.getData()) || CollUtil.isEmpty(response.getData())) {
            return null;
        }

        return response.getData();
    }
}
