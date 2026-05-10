package com.zzh.xiaohashu.user.biz.service.impl;

import com.google.common.base.Preconditions;
import com.zzh.framework.biz.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.ParamUtils;
import com.zzh.xiaohashu.oss.api.FileFeignApi;
import com.zzh.xiaohashu.user.biz.domain.dataobject.UserDO;
import com.zzh.xiaohashu.user.biz.domain.mapper.UserDOMapper;
import com.zzh.xiaohashu.user.biz.enums.ResponseCodeEnum;
import com.zzh.xiaohashu.user.biz.enums.SexEnum;
import com.zzh.xiaohashu.user.biz.model.dto.UpdateUserInfoReqDTO;
import com.zzh.xiaohashu.user.biz.rpc.OssRpcService;
import com.zzh.xiaohashu.user.biz.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
@Slf4j
public class UserServiceImpl implements UserService {
    @Resource
    private UserDOMapper userDOMapper;
    @Resource
    private OssRpcService ossRpcService;

    /**
     * 更新用户信息
     *
     * @param updateUserInfoReqDTO
     * @return
     */
    @Override
    public Response<?> updateUserInfo(UpdateUserInfoReqDTO updateUserInfoReqDTO) {
        //从 ThreadLocal 获取用户 ID（由 Filter 从请求头设置）
        Long userId = LoginUserContextHolder.getUserId();
        
        if (userId == null) {
            log.warn("用户未登录或 Gateway 未传递用户 ID");
            return Response.fail(ResponseCodeEnum.PARAM_NOT_VALID.getErrorMessage());
        }
        
        UserDO userDO = new UserDO();
        userDO.setId(userId);// 设置当前需要更新的用户 ID
        
        // 标识位：是否需要更新
        boolean needUpdate = false;

        // 头像
        MultipartFile avatarFile = updateUserInfoReqDTO.getAvatar();

        if (Objects.nonNull(avatarFile)) {
            String avatar = ossRpcService.uploadFile(avatarFile);
            log.info("==> 调用 oss 服务成功，上传头像，url：{}", avatar);
            
            // 若上传头像失败，则抛出业务异常
            if (StringUtils.isBlank(avatar)) {
                throw new BizException(ResponseCodeEnum.UPLOAD_AVATAR_FAIL);
            }
            userDO.setAvatar(avatar);
            needUpdate = true;
        }

        // 昵称
        String nickname = updateUserInfoReqDTO.getNickname();
        if (StringUtils.isNotBlank(nickname)) {
            Preconditions.checkArgument(ParamUtils.checkNickname(nickname), //校验条件
                    ResponseCodeEnum.NICK_NAME_VALID_FAIL.getErrorMessage());//错误信息
            userDO.setNickname(nickname);
            needUpdate = true;//标记为需要更新
        }

        // 小哈书号
        String xiaohashuId = updateUserInfoReqDTO.getXiaohashuId();
        if (StringUtils.isNotBlank(xiaohashuId)) {
            Preconditions.checkArgument(ParamUtils.checkXiaohashuId(xiaohashuId), ResponseCodeEnum.XIAOHASHU_ID_VALID_FAIL.getErrorMessage());
            userDO.setXiaohashuId(xiaohashuId);
            needUpdate = true;
        }

        // 性别
        Integer sex = updateUserInfoReqDTO.getSex();
        if (Objects.nonNull(sex)) {
            Preconditions.checkArgument(SexEnum.isValid(sex), ResponseCodeEnum.SEX_VALID_FAIL.getErrorMessage());
            userDO.setSex(sex);
            needUpdate = true;
        }

        // 生日
        LocalDate birthday = updateUserInfoReqDTO.getBirthday();
        if (Objects.nonNull(birthday)) {
            userDO.setBirthday(birthday);
            needUpdate = true;
        }

        // 个人简介
        String introduction = updateUserInfoReqDTO.getIntroduction();
        if (StringUtils.isNotBlank(introduction)) {
            Preconditions.checkArgument(ParamUtils.checkLength(introduction, 100), ResponseCodeEnum.INTRODUCTION_VALID_FAIL.getErrorMessage());
            userDO.setIntroduction(introduction);
            needUpdate = true;
        }

        // 背景图
        MultipartFile backgroundImgFile = updateUserInfoReqDTO.getBackgroundImg();
        if (Objects.nonNull(backgroundImgFile)) {
            String backgroundImg = ossRpcService.uploadFile(backgroundImgFile);
            log.info("==> 调用 oss 服务成功，上传背景图，url：{}", backgroundImg);

            // 若上传背景图失败，则抛出业务异常
            if (StringUtils.isBlank(backgroundImg)) {
                throw new BizException(ResponseCodeEnum.UPLOAD_BACKGROUND_IMG_FAIL);
            }

            userDO.setBackgroundImg(backgroundImg);
            needUpdate = true;
        }

        if (needUpdate) {//true，执行更新
            // 更新用户信息
            userDO.setUpdateTime(LocalDateTime.now());
            userDOMapper.updateById(userDO);
        }
        return Response.success();
    }
}
