package com.zzh.noteflow.user.biz.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.benmanes.caffeine.cache.Cache;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import com.zzh.noteflow.user.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.user.biz.domain.dataobject.UserDO;
import com.zzh.noteflow.user.biz.domain.mapper.UserDOMapper;
import com.zzh.noteflow.user.biz.model.dto.FindUserProfileReqDTO;
import com.zzh.noteflow.user.biz.model.vo.FindUserProfileRspVO;
import com.zzh.noteflow.user.biz.rpc.CountRpcService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * UserServiceImpl#findUserProfile 单元测试：
 * 1. DB 回源时正确填充 userId 与基于 birthday 计算的 age，并写入完整缓存；
 * 2. 命中缺少 userId 的历史脏 Redis 缓存时自动穿透回源 DB 并刷新缓存；
 * 3. 命中合法 Redis 缓存时直接返回，不触发 DB 查询。
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserDOMapper userDOMapper;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    @Mock
    private CountRpcService countRpcService;

    @InjectMocks
    private UserServiceImpl userService;

    @BeforeAll
    static void initStatics() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), UserDO.class);
    }

    @BeforeEach
    void setUp() {
        clearProfileLocalCache();
        LoginUserContextHolder.setUserId(999L);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(threadPoolTaskExecutor.submit(any(Runnable.class))).thenAnswer(inv -> {
            Runnable task = inv.getArgument(0);
            task.run();
            return null;
        });
    }

    @AfterEach
    void tearDown() {
        clearProfileLocalCache();
        LoginUserContextHolder.remove();
    }

    private static void clearProfileLocalCache() {
        Cache<?, ?> cache = (Cache<?, ?>) ReflectionTestUtils.getField(UserServiceImpl.class, "PROFILE_LOCAL_CACHE");
        if (cache != null) {
            cache.invalidateAll();
        }
    }

    @Test
    void findUserProfile_whenCacheMiss_shouldReturnUserIdAndCalculatedAgeAndWriteCache() {
        Long targetUserId = 104L;
        String redisKey = RedisKeyConstants.buildUserProfileKey(targetUserId);
        LocalDate birthday = LocalDate.of(2000, 5, 10);

        when(valueOperations.get(redisKey)).thenReturn(null);
        UserDO userDO = UserDO.builder()
                .id(targetUserId)
                .avatar("https://cdn.example.com/avatar.png")
                .nickname("测试用户")
                .noteflowId("10004")
                .sex(1)
                .birthday(birthday)
                .introduction("hello")
                .build();
        when(userDOMapper.selectOne(any())).thenReturn(userDO);
        when(countRpcService.findUserCountById(targetUserId)).thenReturn(
                FindUserCountsByIdRspVO.builder()
                        .fansTotal(10L)
                        .followingTotal(5L)
                        .likeTotal(20L)
                        .collectTotal(8L)
                        .noteTotal(3L)
                        .build()
        );

        Response<FindUserProfileRspVO> rsp = userService.findUserProfile(
                FindUserProfileReqDTO.builder().userId(targetUserId).build());

        assertTrue(rsp.isSuccess());
        assertNotNull(rsp.getData());
        assertEquals(targetUserId, rsp.getData().getUserId());
        assertEquals(DateUtils.calculateAge(birthday), rsp.getData().getAge());
        assertEquals("测试用户", rsp.getData().getNickname());

        ArgumentCaptor<String> cachedJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(eq(redisKey), cachedJsonCaptor.capture(), anyLong(), eq(TimeUnit.SECONDS));
        FindUserProfileRspVO cachedVo = JsonUtils.parseObject(cachedJsonCaptor.getValue(), FindUserProfileRspVO.class);
        assertEquals(targetUserId, cachedVo.getUserId());
        assertEquals(DateUtils.calculateAge(birthday), cachedVo.getAge());
    }

    @Test
    void findUserProfile_whenRedisHasDirtyCacheWithoutUserId_shouldFallbackToDbAndOverwriteCache() {
        Long targetUserId = 105L;
        String redisKey = RedisKeyConstants.buildUserProfileKey(targetUserId);
        LocalDate birthday = LocalDate.of(1998, 1, 15);

        // 模拟历史旧代码写入的脏缓存（缺少 userId 且 age 为 0）
        FindUserProfileRspVO dirtyCache = FindUserProfileRspVO.builder()
                .userId(null)
                .nickname("旧缓存用户")
                .age(0)
                .build();
        when(valueOperations.get(redisKey)).thenReturn(JsonUtils.toJsonString(dirtyCache));

        UserDO userDO = UserDO.builder()
                .id(targetUserId)
                .nickname("真实用户")
                .noteflowId("10005")
                .birthday(birthday)
                .build();
        when(userDOMapper.selectOne(any())).thenReturn(userDO);
        when(countRpcService.findUserCountById(targetUserId)).thenReturn(null);

        Response<FindUserProfileRspVO> rsp = userService.findUserProfile(
                FindUserProfileReqDTO.builder().userId(targetUserId).build());

        assertTrue(rsp.isSuccess());
        assertEquals(targetUserId, rsp.getData().getUserId());
        assertEquals(DateUtils.calculateAge(birthday), rsp.getData().getAge());
        verify(userDOMapper, times(1)).selectOne(any());
        verify(valueOperations, times(1)).set(eq(redisKey), anyString(), anyLong(), eq(TimeUnit.SECONDS));
    }

    @Test
    void findUserProfile_whenRedisHasValidCache_shouldReturnDirectlyWithoutQueryingDb() {
        Long targetUserId = 106L;
        String redisKey = RedisKeyConstants.buildUserProfileKey(targetUserId);

        FindUserProfileRspVO validCache = FindUserProfileRspVO.builder()
                .userId(targetUserId)
                .nickname("缓存命中用户")
                .age(25)
                .build();
        when(valueOperations.get(redisKey)).thenReturn(JsonUtils.toJsonString(validCache));

        Response<FindUserProfileRspVO> rsp = userService.findUserProfile(
                FindUserProfileReqDTO.builder().userId(targetUserId).build());

        assertTrue(rsp.isSuccess());
        assertEquals(targetUserId, rsp.getData().getUserId());
        assertEquals(25, rsp.getData().getAge());
        verify(userDOMapper, never()).selectOne(any());
    }
}
