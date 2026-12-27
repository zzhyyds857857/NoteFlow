package com.zzh.noteflow.user.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.eumns.DeletedEnum;
import com.zzh.framework.common.eumns.StatusEnum;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.framework.common.util.NumberUtils;
import com.zzh.framework.common.util.ParamUtils;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import com.zzh.noteflow.user.biz.constant.MQConstants;
import com.zzh.noteflow.user.biz.model.dto.FindUserProfileReqDTO;
import com.zzh.noteflow.user.biz.model.vo.FindUserProfileRspVO;
import com.zzh.noteflow.user.biz.rpc.CountRpcService;
import com.zzh.noteflow.user.biz.rpc.DistributedIdGeneratorRpcService;
import com.zzh.noteflow.user.dto.req.*;
import com.zzh.noteflow.user.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.user.biz.constant.RoleConstants;
import com.zzh.noteflow.user.biz.domain.dataobject.RoleDO;
import com.zzh.noteflow.user.biz.domain.dataobject.UserDO;
import com.zzh.noteflow.user.biz.domain.dataobject.UserRoleDO;
import com.zzh.noteflow.user.biz.domain.mapper.RoleDOMapper;
import com.zzh.noteflow.user.biz.domain.mapper.UserDOMapper;
import com.zzh.noteflow.user.biz.domain.mapper.UserRoleDOMapper;
import com.zzh.noteflow.user.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.user.biz.enums.SexEnum;
import com.zzh.noteflow.user.biz.model.dto.UpdateUserInfoReqDTO;
import com.zzh.noteflow.user.biz.rpc.OssRpcService;
import com.zzh.noteflow.user.biz.service.UserService;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByPhoneRspVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.alibaba.druid.sql.ast.DistributedByType.Random;

@Service
@Slf4j
public class UserServiceImpl implements UserService {
    @Resource
    private UserDOMapper userDOMapper;
    @Resource
    private OssRpcService ossRpcService;
    @Resource
    private UserRoleDOMapper userRoleDOMapper;
    @Resource
    private RoleDOMapper roleDOMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource
    private CountRpcService countRpcService;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    /**
     * 用户信息本地缓存
     */
    private static final Cache<Long, FindUserByIdRspVO> LOCAL_CACHE = Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(1, TimeUnit.HOURS) // 设置缓存条目在写入后 1 小时过期
            .build();

    /**
     * 用户主页信息本地缓存
     */
    private static final Cache<Long, FindUserProfileRspVO> PROFILE_LOCAL_CACHE = Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(5, TimeUnit.MINUTES) // 设置缓存条目在写入后 5 分钟过期
            .build();


    /**
     * 更新用户信息
     *
     * @param updateUserInfoReqDTO
     * @return
     */
    @Override
    public Response<?> updateUserInfo(UpdateUserInfoReqDTO updateUserInfoReqDTO) {
        // 被更新的用户 ID
        Long userId = updateUserInfoReqDTO.getUserId();
        // 当前登录的用户 ID
        Long loginUserId = LoginUserContextHolder.getUserId();

        // 非号主本人，无法修改其个人信息
        if (!Objects.equals(loginUserId, userId)) {
            throw new BizException(ResponseCodeEnum.CANT_UPDATE_OTHER_USER_PROFILE);
        }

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

        // NoteFlow号
        String noteflowId = updateUserInfoReqDTO.getNoteflowId();
        if (StringUtils.isNotBlank(noteflowId)) {
            Preconditions.checkArgument(ParamUtils.checkNoteflowId(noteflowId), ResponseCodeEnum.NOTEFLOW_ID_VALID_FAIL.getErrorMessage());
            userDO.setNoteflowId(noteflowId);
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

            // 删除用户缓存
            deleteUserRedisCache(userId);

            // 更新用户信息
            userDO.setUpdateTime(LocalDateTime.now());
            userDOMapper.updateById(userDO);

            // 延时双删
            sendDelayDeleteUserRedisCacheMQ(userId);
        }
        return Response.success();
    }

    /**
     * 异步发送延时消息
     *
     * @param userId
     */
    private void sendDelayDeleteUserRedisCacheMQ(Long userId) {
        Message<String> message = MessageBuilder.withPayload(String.valueOf(userId))
                .build();

        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELAY_DELETE_USER_REDIS_CACHE, message,
                new SendCallback() {
                    @Override
                    public void onSuccess(SendResult sendResult) {
                        log.info("## 延时删除 Redis 用户缓存消息发送成功...");
                    }

                    @Override
                    public void onException(Throwable e) {
                        log.error("## 延时删除 Redis 用户缓存消息发送失败...", e);
                    }
                },
                3000, // 超时时间
                1 // 延迟级别，1 表示延时 1s
        );
    }

    /**
     * 删除 Redis 中的用户缓存
     *
     * @param userId
     */
    private void deleteUserRedisCache(Long userId) {
        // 构建 Redis Key
        String userInfoRedisKey = RedisKeyConstants.buildUserInfoKey(userId);
        String userProfileRedisKey = RedisKeyConstants.buildUserProfileKey(userId);

        // 批量删除
        redisTemplate.delete(Arrays.asList(userInfoRedisKey, userProfileRedisKey));
    }

    /**
     * 用户注册
     *
     * @param registerUserReqDTO
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Response<Long> register(RegisterUserReqDTO registerUserReqDTO) {
        String phone = registerUserReqDTO.getPhone();

        // 先判断该手机号是否已被注册
        UserDO userDO1 = userDOMapper.selectByPhone(phone);

        log.info("==> 用户是否注册, phone: {}, userDO: {}", phone, JsonUtils.toJsonString(userDO1));

        // 若已注册，则直接返回用户 ID
        if (Objects.nonNull(userDO1)) {
            return Response.success(userDO1.getId());
        }

        // 否则注册新用户
        // 获取全局自增的NoteFlow ID
        //Long noteflowId = redisTemplate.opsForValue().increment(RedisKeyConstants.NOTEFLOW_ID_GENERATOR_KEY);

        // RPC: 调用分布式 ID 生成服务生成NoteFlow ID
        String noteflowId = distributedIdGeneratorRpcService.getNoteflowId();

        // RPC: 调用分布式 ID 生成服务生成用户 ID
        String userIdStr = distributedIdGeneratorRpcService.getUserId();
        Long userId = Long.valueOf(userIdStr);

        UserDO userDO = UserDO.builder()
                .id(userId)
                .phone(phone)
                .noteflowId(String.valueOf(noteflowId)) // 自动生成NoteFlow 号 ID
                .nickname("NoteFlow用户" + noteflowId) // 自动生成昵称, 如：NoteFlow用户10000
                .status(StatusEnum.ENABLE.getValue()) // 状态为启用
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .isDeleted(DeletedEnum.NO.getValue()) // 逻辑删除
                .build();

        // 添加入库
        userDOMapper.insert(userDO);

        // 获取刚刚添加入库的用户 ID
        //Long userId = userDO.getId();

        // 给该用户分配一个默认角色
        UserRoleDO userRoleDO = UserRoleDO.builder()
                .userId(userId)
                .roleId(RoleConstants.COMMON_USER_ROLE_ID)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .isDeleted(DeletedEnum.NO.getValue())
                .build();
        userRoleDOMapper.insert(userRoleDO);

        RoleDO roleDO = roleDOMapper.selectByPrimaryKey(RoleConstants.COMMON_USER_ROLE_ID);
        
        if (Objects.isNull(roleDO)) {
            log.error("==> 默认角色不存在, roleId: {}", RoleConstants.COMMON_USER_ROLE_ID);
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }

        // 将该用户的角色 ID 存入 Redis 中
        List<String> roles = new ArrayList<>(1);
        roles.add(roleDO.getRoleKey());

        String userRolesKey = RedisKeyConstants.buildUserRoleKey(userId);
        redisTemplate.opsForValue().set(userRolesKey, JsonUtils.toJsonString(roles));

        return Response.success(userId);
    }

    /**
     * 根据手机号查询用户信息
     *
     * @param findUserByPhoneReqDTO
     * @return
     */
    @Override
    public Response<FindUserByPhoneRspVO> findByPhone(FindUserByPhoneReqDTO findUserByPhoneReqDTO) {
        String phone = findUserByPhoneReqDTO.getPhone();

        // 根据手机号查询用户信息
        UserDO userDO = userDOMapper.selectByPhone(phone);

        // 判空
        if (Objects.isNull(userDO)) {
            throw new BizException(ResponseCodeEnum.USER_NOT_FOUND);
        }

        // 构建返参
        FindUserByPhoneRspVO findUserByPhoneRspDTO = FindUserByPhoneRspVO.builder()
                .id(userDO.getId())
                .password(userDO.getPassword())
                .build();

        return Response.success(findUserByPhoneRspDTO);
    }

    /**
     * 修改密码
     *
     * @param updateUserPasswordReqDTO
     * @return
     */
    @Override
    public Response<Void> updatePassword(UpdateUserPasswordReqDTO updateUserPasswordReqDTO) {
        // 获取当前请求对应的用户 ID
        Long userId = LoginUserContextHolder.getUserId();

        UserDO userDO = UserDO.builder()
                .id(userId)
                .password(updateUserPasswordReqDTO.getEncodePassword()) // 加密后的密码
                .updateTime(LocalDateTime.now())
                .build();
        // 更新密码
        userDOMapper.updateById(userDO);

        return Response.success();
    }

    /**
     * 根据用户 ID 查询用户信息
     *
     * @param findUserByIdReqDTO
     * @return
     */
    @Override
    public Response<FindUserByIdRspVO> findById(FindUserByIdReqDTO findUserByIdReqDTO) {
        Long userId = findUserByIdReqDTO.getId();

        // 先从本地缓存中查询
        FindUserByIdRspVO findUserByIdRspVOLocalCache = LOCAL_CACHE.getIfPresent(userId);
        if (Objects.nonNull(findUserByIdRspVOLocalCache)) {
            log.info("==> 命中了本地缓存；{}", findUserByIdRspVOLocalCache);
            return Response.success(findUserByIdRspVOLocalCache);
        }

        // 用户缓存 Redis Key
        String userInfoRedisKey = RedisKeyConstants.buildUserInfoKey(userId);

        // 先从 Redis 缓存中查询
        String userInfoRedisValue= (String) redisTemplate.opsForValue().get(userInfoRedisKey);

        // 若 Redis 缓存中存在该用户信息
        if (StringUtils.isNotBlank(userInfoRedisValue)) {
            // 将存储的 Json 字符串转换成对象，并返回
            FindUserByIdRspVO findUserByIdRspVO = JsonUtils.parseObject(userInfoRedisValue, FindUserByIdRspVO.class);
            // 异步线程中将用户信息存入本地缓存
            threadPoolTaskExecutor.submit(()->{//submit提交任务后会立即返回一个 Future 对象
                if(Objects.nonNull(findUserByIdRspVO)){
                    // 写入本地缓存
                    LOCAL_CACHE.put(userId, findUserByIdRspVO);
                }
            });
            return Response.success(findUserByIdRspVO);
        }

        // 根据用户 ID 查询用户信息
        LambdaQueryWrapper<UserDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.select(UserDO::getId,UserDO::getNickname,UserDO::getAvatar,UserDO::getIntroduction)
                .eq(UserDO::getId,userId)
                .eq(UserDO::getStatus,0)
                .eq(UserDO::getIsDeleted,false);
        UserDO userDO = userDOMapper.selectOne(queryWrapper);

        // 判空
        if (Objects.isNull(userDO)) {
            // 为空 异步缓存一个空值入到 Redis 缓存
            threadPoolTaskExecutor.execute(() -> {//execute提交任务后没有返回值 不关心它是否出错或何时结束
                // 防止缓存穿透，将空数据存入 Redis 缓存 (过期时间不宜设置过长)
                // 保底1分钟 + 随机秒数
                long expireSeconds = 60 + RandomUtil.randomInt(60);
                redisTemplate.opsForValue().set(userInfoRedisKey, "null", expireSeconds, TimeUnit.SECONDS);
            });
            //并提示该用户不存在
            throw new BizException(ResponseCodeEnum.USER_NOT_FOUND);
        }

        // 构建返参
        FindUserByIdRspVO findUserByIdRspVO = FindUserByIdRspVO.builder()
                .id(userId)
                .nickName(userDO.getNickname())
                .avatar(userDO.getAvatar())
                .introduction(userDO.getIntroduction())
                .build();

        // 异步将用户信息存入 Redis 缓存，提升响应速度
        threadPoolTaskExecutor.submit(() -> {
            // 过期时间（保底1天 + 随机秒数，将缓存过期时间打散，防止同一时间大量缓存失效，导致数据库压力太大）
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
            redisTemplate.opsForValue()
                    .set(userInfoRedisKey, JsonUtils.toJsonString(findUserByIdRspVO), expireSeconds, TimeUnit.SECONDS);
        });

        return Response.success(findUserByIdRspVO);
    }

    /**
     * 根据用户 ID 集合查询用户信息
     *
     * @param findUsersByIdsReqDTO
     * @return
     */
    @Override
    public Response<List<FindUserByIdRspVO>> findByIds(FindUsersByIdsReqDTO findUsersByIdsReqDTO) {
        // 需要查询的用户 ID 集合
        List<Long> userIds = findUsersByIdsReqDTO.getIds();
        // 构建 Redis Key 集合
        List<String> redisKeys = userIds.stream().map(RedisKeyConstants::buildUserInfoKey).toList();
        // 先从 Redis 缓存中查, multiGet 批量查询提升性能 一次性从 Redis 获取多个key的值
        List<Object> redisValues = redisTemplate.opsForValue().multiGet(redisKeys);

        // 如果缓存中不为空
        if(CollUtil.isNotEmpty(redisValues)){
            // 过滤掉为空的数据
            redisValues=redisValues.stream().filter(Objects::nonNull).toList();
        }

        // 返参
        List<FindUserByIdRspVO> findUserByIdRspVOS= Lists.newArrayList();

        // 将过滤后的缓存集合，转换为 VO 返参实体类
        if(CollUtil.isNotEmpty(redisValues)){
            findUserByIdRspVOS = redisValues.stream()
                    .map(redisvalue -> JsonUtils.parseObject(String.valueOf(redisvalue), FindUserByIdRspVO.class))
                    .collect(Collectors.toList());
        }

        // 如果被查询的用户信息，都在 Redis 缓存中, 则直接返回
        if(CollUtil.size(userIds)==CollUtil.size(findUserByIdRspVOS)){
            return Response.success(findUserByIdRspVOS);
        }

        // 还有另外两种情况：一种是缓存里没有用户信息数据，还有一种是缓存里数据不全，需要从数据库中补充
        // 筛选出缓存里没有的用户数据，去查数据库

        List<Long> userIdsNeedQuery = null;

        if(CollUtil.isNotEmpty(findUserByIdRspVOS)){
            // 将 findUserInfoByIdRspDTOS 集合转 Map
            Map<Long, FindUserByIdRspVO> map = findUserByIdRspVOS.stream()
                    .collect(Collectors.toMap(FindUserByIdRspVO::getId, findUserByIdRspVO -> findUserByIdRspVO));

            // 筛选出需要查 DB 的用户 ID
            userIdsNeedQuery = userIds.stream().filter(id -> Objects.isNull(map.get(id))).toList();
        }
        else {
            // 缓存中一条用户信息都没查到，则提交的用户 ID 集合都需要查数据库
            userIdsNeedQuery = userIds;
        }
        // 从数据库中批量查询
        LambdaQueryWrapper<UserDO> querywrapper = new LambdaQueryWrapper<>();
        querywrapper.select(UserDO::getId,UserDO::getNickname,UserDO::getAvatar,UserDO::getIntroduction)
                .in(UserDO::getId,userIdsNeedQuery)
                .eq(UserDO::getStatus,0)
                .eq(UserDO::getIsDeleted,false);
        List<UserDO> userDOS = userDOMapper.selectList(querywrapper);

        List<FindUserByIdRspVO> findUserByIdRspVOS2 = null;

        // 若数据库查询的记录不为空
        if(CollUtil.isNotEmpty(userDOS)){
            // DO 转 VO
            findUserByIdRspVOS2 = userDOS.stream().map(userDO -> FindUserByIdRspVO.builder()
                    .id(userDO.getId())
                    .nickName(userDO.getNickname())
                    .avatar(userDO.getAvatar())
                    .introduction(userDO.getIntroduction()).build())
                    .collect(Collectors.toList());

            //异步线程将用户信息同步到 Redis 中
            List<FindUserByIdRspVO> finalFindUserByIdRspVOS = findUserByIdRspVOS2;
            threadPoolTaskExecutor.submit(() -> {
                // VO 集合转 Map 方便根据用户 ID 获取对应的 VO 实体类
                Map<Long, FindUserByIdRspVO> map = finalFindUserByIdRspVOS.stream()
                        .collect(Collectors.toMap(FindUserByIdRspVO::getId, findUserByIdRspVO -> findUserByIdRspVO));

                // 执行 pipeline 操作
                redisTemplate.executePipelined(new SessionCallback<>() {
                    //SessionCallback 回调接口，用于在 Redis 会话中执行一系列操作
                    @Override
                    public Object execute(RedisOperations operations) {// 在这里执行多个Redis命令 所有命令通过同一个连接中批量执行发送
                        for (UserDO userDO : userDOS) {
                            Long userId = userDO.getId();

                            // 用户信息缓存 Redis Key
                            String userInfoRedisKey = RedisKeyConstants.buildUserInfoKey(userId);

                            // VO 转 JSON 字符串
                            FindUserByIdRspVO findUserByIdRspVO = map.get(userId);
                            String value = JsonUtils.toJsonString(findUserByIdRspVO);

                            // 过期时间（保底1天 + 随机秒数，将缓存过期时间打散，防止同一时间大量缓存失效，导致数据库压力太大）
                            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                            operations.opsForValue().set(userInfoRedisKey, value, expireSeconds, TimeUnit.SECONDS);
                            // 命令被加入管道队列，不立即执行
                        }
                        return null;//不需要返回所有命令的响应列表
                    }
                });
            });
        }
        // 合并数据
        if(CollUtil.isNotEmpty(findUserByIdRspVOS2)){
            findUserByIdRspVOS.addAll(findUserByIdRspVOS2);
        }
        return Response.success(findUserByIdRspVOS);
    }

    /**
     * 获取用户主页信息
     *
     * @param findUserProfileReqDTO
     * @return
     */
    @Override
    public Response<FindUserProfileRspVO> findUserProfile(FindUserProfileReqDTO findUserProfileReqDTO) {
        // 要查询的用户 ID
        Long userId = findUserProfileReqDTO.getUserId();

        // 若入参中用户 ID 为空，则查询当前登录用户
        if (Objects.isNull(userId)) {
            userId = LoginUserContextHolder.getUserId();
        }

        // 1. 优先查本地缓存
        if(!Objects.equals(userId, LoginUserContextHolder.getUserId())){// 如果是用户本人查看自己的主页，则不走本地缓存（对本人保证实时性）
            FindUserProfileRspVO userProfileLocalCache = PROFILE_LOCAL_CACHE.getIfPresent(userId);
            if (Objects.nonNull(userProfileLocalCache) && Objects.nonNull(userProfileLocalCache.getUserId())) {
                log.info("## 用户主页信息命中本地缓存: {}", JsonUtils.toJsonString(userProfileLocalCache));
                return Response.success(userProfileLocalCache);
            }
        }

        // 2. 优先查询缓存
        String userProfileRedisKey = RedisKeyConstants.buildUserProfileKey(userId);

        String userProfileJson = (String) redisTemplate.opsForValue().get(userProfileRedisKey);

        if (StringUtils.isNotBlank(userProfileJson)) {
            FindUserProfileRspVO findUserProfileRspVO = JsonUtils.parseObject(userProfileJson, FindUserProfileRspVO.class);
            // 兼容历史缺失 userId 的脏缓存：若 userId 为空，则穿透回源 DB 并覆写缓存
            if (Objects.nonNull(findUserProfileRspVO) && Objects.nonNull(findUserProfileRspVO.getUserId())) {
                // 异步同步到本地缓存
                syncUserProfile2LocalCache(userId, findUserProfileRspVO);
                // 如果是博主本人查看，保证计数的实时性
                authorGetActualCountData(userId, findUserProfileRspVO);

                return Response.success(findUserProfileRspVO);
            }
        }

        // 3. 若 Redis 中无缓存，再查询数据库
        LambdaQueryWrapper<UserDO> querywrapper = new LambdaQueryWrapper<>();
        querywrapper.select(UserDO::getId, UserDO::getAvatar, UserDO::getNickname, UserDO::getNoteflowId,
                        UserDO::getSex, UserDO::getBirthday, UserDO::getIntroduction)
                .eq(UserDO::getId, userId);
        UserDO userDO = userDOMapper.selectOne(querywrapper);

        if (Objects.isNull(userDO)) {
            throw new BizException(ResponseCodeEnum.USER_NOT_FOUND);
        }

        // 构建返参 VO
        FindUserProfileRspVO findUserProfileRspVO = FindUserProfileRspVO.builder()
                .userId(Objects.nonNull(userDO.getId()) ? userDO.getId() : userId)
                .avatar(userDO.getAvatar())
                .nickname(userDO.getNickname())
                .noteflowId(userDO.getNoteflowId())
                .sex(userDO.getSex())
                .introduction(userDO.getIntroduction())
                .build();

        // 计算年龄
        LocalDate birthday = userDO.getBirthday();
        findUserProfileRspVO.setAge(Objects.isNull(birthday) ? 0 : DateUtils.calculateAge(birthday));


        // RPC: Feign 调用计数服务
        // 关注数、粉丝数、收藏与点赞总数；发布的笔记数，获得的点赞数、收藏数
        rpcCountServiceAndSetData(userId, findUserProfileRspVO);


        // 异步同步到 Redis 中
        syncUserProfile2Redis(userProfileRedisKey, findUserProfileRspVO);
        // 异步同步到本地缓存
        syncUserProfile2LocalCache(userId, findUserProfileRspVO);

        return Response.success(findUserProfileRspVO);
    }

    /**
     * 作者本人获取真实的计数数据（保证实时性）
     *
     * @param userId
     * @param findUserProfileRspVO
     */
    private void authorGetActualCountData(Long userId, FindUserProfileRspVO findUserProfileRspVO) {
        if (Objects.equals(userId, LoginUserContextHolder.getUserId())) { // 如果是博主本人
            rpcCountServiceAndSetData(userId, findUserProfileRspVO);
        }
    }

    /**
     * Feign 调用计数服务, 并设置计数数据
     *
     * @param userId
     * @param findUserProfileRspVO
     */
    private void rpcCountServiceAndSetData(Long userId, FindUserProfileRspVO findUserProfileRspVO) {
        FindUserCountsByIdRspVO findUserCountsByIdRspVO = countRpcService.findUserCountById(userId);

        if (Objects.nonNull(findUserCountsByIdRspVO)) {
            Long fansTotal = findUserCountsByIdRspVO.getFansTotal();
            Long followingTotal = findUserCountsByIdRspVO.getFollowingTotal();
            Long likeTotal = findUserCountsByIdRspVO.getLikeTotal();
            Long collectTotal = findUserCountsByIdRspVO.getCollectTotal();
            Long noteTotal = findUserCountsByIdRspVO.getNoteTotal();

            findUserProfileRspVO.setFansTotal(NumberUtils.formatNumberString(fansTotal));
            findUserProfileRspVO.setFollowingTotal(NumberUtils.formatNumberString(followingTotal));
            findUserProfileRspVO.setLikeAndCollectTotal(NumberUtils.formatNumberString(likeTotal + collectTotal));
            findUserProfileRspVO.setNoteTotal(NumberUtils.formatNumberString(noteTotal));
            findUserProfileRspVO.setLikeTotal(NumberUtils.formatNumberString(likeTotal));
            findUserProfileRspVO.setCollectTotal(NumberUtils.formatNumberString(collectTotal));
        }
    }

    /**
     * 异步同步到本地缓存
     *
     * @param userId
     * @param findUserProfileRspVO
     */
    private void syncUserProfile2LocalCache(Long userId, FindUserProfileRspVO findUserProfileRspVO) {
        threadPoolTaskExecutor.submit(() -> {
            PROFILE_LOCAL_CACHE.put(userId, findUserProfileRspVO);
        });
    }

    /**
     * 异步同步到 Redis 中
     *
     * @param userProfileRedisKey
     * @param findUserProfileRspVO
     */
    private void syncUserProfile2Redis(String userProfileRedisKey, FindUserProfileRspVO findUserProfileRspVO) {
        threadPoolTaskExecutor.submit(() -> {
            // 设置随机过期时间 (2小时以内)
            long expireTime = 60*60 + RandomUtil.randomInt(60 * 60);

            // 将 VO 转为 Json 字符串写入到 Redis 中
            redisTemplate.opsForValue().set(userProfileRedisKey, JsonUtils.toJsonString(findUserProfileRspVO), expireTime, TimeUnit.SECONDS);
        });
    }
}
