package com.zzh.noteflow.search.canal;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CanalClient 地址校验与防御性启动检查零依赖单元测试
 */
class CanalClientTest {

    private final CanalClient canalClient = new CanalClient();

    @Test
    void parseSocketAddress_validAddress_shouldReturnInetSocketAddress() {
        InetSocketAddress addr = canalClient.parseSocketAddress("127.0.0.1:11111");
        assertEquals("127.0.0.1", addr.getHostString());
        assertEquals(11111, addr.getPort());
    }

    @Test
    void parseSocketAddress_blankOrMalformed_shouldThrowClearIllegalStateException() {
        IllegalStateException blankEx = assertThrows(IllegalStateException.class,
                () -> canalClient.parseSocketAddress("  "));
        assertTrue(blankEx.getMessage().contains("canal.address"));

        assertThrows(IllegalStateException.class, () -> canalClient.parseSocketAddress("127.0.0.1"));
        assertThrows(IllegalStateException.class, () -> canalClient.parseSocketAddress("127.0.0.1:abc"));
        assertThrows(IllegalStateException.class, () -> canalClient.parseSocketAddress("127.0.0.1:70000"));
    }
}
