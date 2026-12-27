package com.zzh.noteflow.user.biz.cache;

import com.zzh.noteflow.user.biz.model.vo.FindUserProfileRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserCacheManagerTest {

    @Test
    void shouldPutGetInvalidateAndClearUserAndProfileCaches() {
        UserCacheManager cacheManager = new UserCacheManager();

        FindUserByIdRspVO userInfo = FindUserByIdRspVO.builder().id(1L).nickName("Alice").build();
        FindUserProfileRspVO profile = FindUserProfileRspVO.builder().userId(1L).nickname("Alice").build();

        cacheManager.putUserInfo(1L, userInfo);
        cacheManager.putUserProfile(1L, profile);

        assertEquals("Alice", cacheManager.getUserInfo(1L).getNickName());
        assertEquals("Alice", cacheManager.getUserProfile(1L).getNickname());

        cacheManager.invalidateUser(1L);
        assertNull(cacheManager.getUserInfo(1L));
        assertNull(cacheManager.getUserProfile(1L));

        cacheManager.putUserInfo(2L, FindUserByIdRspVO.builder().id(2L).nickName("Bob").build());
        cacheManager.putUserProfile(2L, FindUserProfileRspVO.builder().userId(2L).nickname("Bob").build());
        cacheManager.clearAll();
        assertNull(cacheManager.getUserInfo(2L));
        assertNull(cacheManager.getUserProfile(2L));
    }

    @Test
    void shouldSafelyIgnoreNullKeysAndValues() {
        UserCacheManager cacheManager = new UserCacheManager();
        assertDoesNotThrow(() -> {
            assertNull(cacheManager.getUserInfo(null));
            assertNull(cacheManager.getUserProfile(null));
            cacheManager.putUserInfo(null, null);
            cacheManager.putUserProfile(null, null);
            cacheManager.invalidateUser(null);
        });
    }
}
