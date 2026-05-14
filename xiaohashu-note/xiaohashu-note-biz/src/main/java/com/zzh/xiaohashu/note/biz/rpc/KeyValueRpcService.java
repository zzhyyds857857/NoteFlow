package com.zzh.xiaohashu.note.biz.rpc;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.kv.api.KeyValueFeignApi;
import com.zzh.xiaohashu.kv.dto.req.AddNoteContentReqDTO;
import com.zzh.xiaohashu.kv.dto.req.DeleteNoteContentReqDTO;
import com.zzh.xiaohashu.kv.dto.req.FindNoteContentReqDTO;
import com.zzh.xiaohashu.kv.dto.rsp.FindNoteContentRspVO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class KeyValueRpcService {
    @Resource
    private KeyValueFeignApi keyValueFeignApi;

    /**
     * 保存笔记内容
     *
     * @param uuid 笔记 UUID
     * @param content 笔记内容
     * @return 保存结果
     */
    public boolean saveNoteContent(String uuid, String content){
        AddNoteContentReqDTO addNoteContentReqDTO =new AddNoteContentReqDTO();
        addNoteContentReqDTO.setUuid(uuid);
        addNoteContentReqDTO.setContent(content);

        Response<Void> response = keyValueFeignApi.addNoteContent(addNoteContentReqDTO);

        if(Objects.isNull(response)|| !response.isSuccess()){
            return false;
        }
        return true;
    }

    /**
     * 删除笔记内容
     *
     * @param uuid 笔记 UUID
     * @return 删除结果
     */
    public boolean deleteNoteContent(String uuid){
        DeleteNoteContentReqDTO deleteNoteContentReqDTO =new DeleteNoteContentReqDTO();
        deleteNoteContentReqDTO.setUuid(uuid);

        Response<?> response = keyValueFeignApi.deleteNoteContent(deleteNoteContentReqDTO);

        if(Objects.isNull(response)|| !response.isSuccess()){
            return false;
        }
        return true;
    }

    /**
     * 查询笔记内容
     *
     * @param uuid 笔记 UUID
     * @return 笔记内容
     */
    public String findNoteContent(String uuid){
        FindNoteContentReqDTO findNoteContentReqDTO =new FindNoteContentReqDTO();
        findNoteContentReqDTO.setUuid(uuid);

        Response<FindNoteContentRspVO> response = keyValueFeignApi.findNoteContent(findNoteContentReqDTO);
        if(Objects.isNull(response)|| !response.isSuccess()){
            return null;
        }
        return response.getData().getContent();
    }
}
