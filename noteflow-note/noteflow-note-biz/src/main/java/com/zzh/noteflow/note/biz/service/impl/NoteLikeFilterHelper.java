package com.zzh.noteflow.note.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.common.collect.Lists;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCollectionDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteLikeDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteLikeDOMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * 笔记点赞/收藏过滤器与 ZSet 缓存初始化协作组件
 * <p>
 * 供 NoteQueryService 与 NoteInteractionService 共用，收口 Bloom / Roaring Bitmap 开关与 Lua 路径策略。
 */
@Service
@Slf4j
public class NoteLikeFilterHelper {

    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource
    private NoteLikeDOMapper noteLikeDOMapper;
    @Resource
    private NoteCollectionDOMapper noteCollectionDOMapper;

    /**
     * 点赞状态校验方案（压测对比用，配置项：noteflow.note.like-check）
     * bloom  - Redis Bloom 过滤器（项目原方案，默认）
     * bitmap - Redis Roaring Bitmap（对照方案，64 位位图）
     */
    @Value("${noteflow.note.like-check:bloom}")
    private String likeCheck = "bloom";

    /** 当前是否使用 Roaring Bitmap 校验点赞状态 */
    public boolean useBitmap() {
        return "bitmap".equalsIgnoreCase(likeCheck);
    }

    /** 点赞状态过滤器的 Key（按用户维度） */
    public String buildUserNoteLikeFilterKey(Long userId) {
        return useBitmap() ? RedisKeyConstants.buildRBitmapUserNoteLikeListKey(userId)
                           : RedisKeyConstants.buildBloomUserNoteLikeListKey(userId);
    }

    /** 批量查询点赞状态的 Lua 脚本路径 */
    public String likeBatchGetLuaPath() {
        return useBitmap() ? "/lua/rbitmap_batch_get_note_liked.lua" : "/lua/bloom_batch_get_note_liked.lua";
    }

    /** 单条查询点赞状态的 Lua 脚本路径 */
    public String likeOnlyCheckLuaPath() {
        return useBitmap() ? "/lua/rbitmap_note_like_only_check.lua" : "/lua/bloom_note_like_only_check.lua";
    }

    /** 点赞校验 Lua 脚本路径 */
    public String likeCheckLuaPath() {
        return useBitmap() ? "/lua/rbitmap_note_like_check.lua" : "/lua/bloom_note_like_check.lua";
    }

    /** 取消点赞校验 Lua 脚本路径 */
    public String unlikeCheckLuaPath() {
        return useBitmap() ? "/lua/rbitmap_note_unlike_check.lua" : "/lua/bloom_note_unlike_check.lua";
    }

    /** 点赞写入 Lua 脚本路径 */
    public String likeAddLuaPath() {
        return useBitmap() ? "/lua/rbitmap_add_note_like_and_expire.lua" : "/lua/bloom_add_note_like_and_expire.lua";
    }

    /**
     * 批量初始化点赞状态过滤器（Bloom / Roaring Bitmap 通用，两个 Lua 的参数形态一致）
     */
    public void batchAddNoteLike2FilterAndExpire(Long userId, long expireSeconds, String filterKey) {
        batchAddNoteLike2BloomAndExpire(userId, expireSeconds, filterKey,
                useBitmap() ? "/lua/rbitmap_batch_add_note_like_and_expire.lua" : "/lua/bloom_batch_add_note_like_and_expire.lua");
    }

    /**
     * 初始化布隆过滤器
     * @param userId
     * @param expireSeconds
     * @param userNoteLikeFilterKey
     */
    private void batchAddNoteLike2BloomAndExpire(Long userId, long expireSeconds, String filterKey) {
        batchAddNoteLike2BloomAndExpire(userId, expireSeconds, filterKey, "/lua/bloom_batch_add_note_like_and_expire.lua");
    }

    private void batchAddNoteLike2BloomAndExpire(Long userId, long expireSeconds, String filterKey, String luaPath) {
            try {
                // 全量同步一下，并设置过期时间
                LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.select(NoteLikeDO::getNoteId)
                        .eq(NoteLikeDO::getUserId, userId)
                        .eq(NoteLikeDO::getStatus, 1);
                List<NoteLikeDO> noteLikeDOS = noteLikeDOMapper.selectList(queryWrapper);

                if (CollUtil.isNotEmpty(noteLikeDOS)) {
                    DefaultRedisScript<Long> script = new DefaultRedisScript<>();
                    // Lua 脚本路径
                    script.setScriptSource(new ResourceScriptSource(new ClassPathResource(luaPath)));
                    // 返回值类型
                    script.setResultType(Long.class);

                    // 构建 Lua 参数
                    List<Object> luaArgs = Lists.newArrayList();
                    noteLikeDOS.forEach(noteLikeDO -> luaArgs.add(noteLikeDO.getNoteId())); // 将每个点赞的笔记 ID 传入
                    luaArgs.add(expireSeconds);  // 最后一个参数是过期时间（秒）
                    redisTemplate.execute(script, Collections.singletonList(filterKey), luaArgs.toArray());
                }
            } catch (Exception e) {
                log.error("## 异步初始化布隆过滤器异常: ", e);
            }
    }

    /**
     * 异步初始化用户点赞笔记 ZSet
     * @param userId
     * @param userNoteLikeZSetKey
     */
    public void asynInitUserNoteLikesZSet(Long userId, String userNoteLikeZSetKey) {
        threadPoolTaskExecutor.execute(() -> {
            // 判断用户笔记点赞 ZSET 是否存在
            boolean hasKey = redisTemplate.hasKey(userNoteLikeZSetKey);

            // 不存在，则重新初始化
            if (!hasKey) {
                // 查询当前用户最新点赞的 100 篇笔记
                List<NoteLikeDO> noteLikeDOS = noteLikeDOMapper.selectLikedByUserIdAndLimit(userId, 100);
                if (CollUtil.isNotEmpty(noteLikeDOS)) {
                    // 保底1天+随机秒数
                    long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                    // 构建 Lua 参数
                    Object[] luaArgs = buildNoteLikeZSetLuaArgs(noteLikeDOS, expireSeconds);

                    DefaultRedisScript<Long> script2 = new DefaultRedisScript<>();
                    // Lua 脚本路径
                    script2.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/batch_add_note_like_zset_and_expire.lua")));
                    // 返回值类型
                    script2.setResultType(Long.class);

                    redisTemplate.execute(script2, Collections.singletonList(userNoteLikeZSetKey), luaArgs);
                }
            }
        });
    }

    /**
     * 构建 Lua 脚本参数
     * @param noteLikeDOS
     * @param expireSeconds
     * @return
     */
    public Object[] buildNoteLikeZSetLuaArgs(List<NoteLikeDO> noteLikeDOS, long expireSeconds) {
        int argsLength = noteLikeDOS.size() * 2 + 1;
        Object[] luaArgs = new Object[argsLength];
        int i=0;
        for (NoteLikeDO noteLikeDO : noteLikeDOS) {
            luaArgs[i] = DateUtils.localDateTime2Timestamp(noteLikeDO.getCreateTime());
            luaArgs[i+1] = noteLikeDO.getNoteId();
            i+=2;
        }
        luaArgs[argsLength-1] = expireSeconds;
        return luaArgs;
    }

    public void batchAddNoteCollect2BloomAndExpire(Long userId, long expireSeconds, String bloomUserNoteCollectListKey) {
        try {
            // 批量查询用户收藏的笔记 ID 全量同步一下，并设置过期时间
            LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.select(NoteCollectionDO::getNoteId)
                    .eq(NoteCollectionDO::getUserId, userId)
                    .eq(NoteCollectionDO::getStatus, 1);
            List<NoteCollectionDO> noteCollectionDOS = noteCollectionDOMapper.selectList(queryWrapper);

            if(CollUtil.isNotEmpty(noteCollectionDOS)){
                DefaultRedisScript<Long> script = new DefaultRedisScript<>();
                // Lua 脚本路径
                script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/bloom_batch_add_note_collect_and_expire.lua")));
                // 返回值类型
                script.setResultType(Long.class);

                // 构建 Lua 参数
                List<Object> luaArgs = Lists.newArrayList();
                noteCollectionDOS.forEach(noteCollectionDO -> luaArgs.add(noteCollectionDO.getNoteId()));// 将每个收藏的笔记 ID 传入
                luaArgs.add(expireSeconds);  // 最后一个参数是过期时间（秒）
                redisTemplate.execute(script, Collections.singletonList(bloomUserNoteCollectListKey), luaArgs.toArray());
            }
        } catch (Exception e) {
            log.error("## 异步初始化【笔记收藏】布隆过滤器异常: ", e);
        }
    }

    /**
     * 异步初始化用户笔记收藏 ZSET
     * @param userId
     * @param userNoteCollectZSetKey
     */
    public void asynInitUserNoteCollectsZSet(Long userId, String userNoteCollectZSetKey) {
        threadPoolTaskExecutor.execute(() -> {
            // 判断用户笔记收藏 ZSET 是否存在
            boolean hasKey = redisTemplate.hasKey(userNoteCollectZSetKey);

            // 不存在，则重新初始化
            if(!hasKey){
                // 查询当前用户最新收藏的 300 篇笔记
                LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.select(NoteCollectionDO::getNoteId,NoteCollectionDO::getCreateTime)
                        .eq(NoteCollectionDO::getUserId, userId)
                        .eq(NoteCollectionDO::getStatus, 1)
                        .orderByDesc(NoteCollectionDO::getCreateTime)
                        .last("limit 300");
                List<NoteCollectionDO> noteCollectionDOS = noteCollectionDOMapper.selectList(queryWrapper);

                if(CollUtil.isNotEmpty(noteCollectionDOS)){
                    // 保底1天+随机秒数
                    long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                    // 构建 Lua 参数
                    Object[] luaArgs = buildNoteCollectZSetLuaArgs(noteCollectionDOS, expireSeconds);

                    DefaultRedisScript<Long> script2 = new DefaultRedisScript<>();
                    // Lua 脚本路径
                    script2.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/batch_add_note_collect_zset_and_expire.lua")));
                    // 返回值类型
                    script2.setResultType(Long.class);
                    redisTemplate.execute(script2, Collections.singletonList(userNoteCollectZSetKey), luaArgs);
                }
            }
        });
    }

    public Object[] buildNoteCollectZSetLuaArgs(List<NoteCollectionDO> noteCollectionDOS, long expireSeconds) {
        int argsLength = noteCollectionDOS.size() * 2 + 1; // 每个笔记收藏关系有 2 个参数（score 和 value），最后再跟一个过期时间
        Object[] luaArgs = new Object[argsLength];
        int i=0;
        for (NoteCollectionDO noteCollectionDO : noteCollectionDOS) {
            luaArgs[i]=DateUtils.localDateTime2Timestamp(noteCollectionDO.getCreateTime());// 收藏时间作为 score
            luaArgs[i + 1] = noteCollectionDO.getNoteId();          // 笔记ID 作为 ZSet value
            i += 2;
        }
        luaArgs[argsLength - 1] = expireSeconds; // 最后一个参数是 ZSet 的过期时间
        return luaArgs;
    }
}
