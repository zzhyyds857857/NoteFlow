package com.zzh.noteflow.oss.biz;

import com.aliyun.oss.OSS;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.oss.biz.config.AliyunOSSProperties;
import com.zzh.noteflow.oss.biz.config.MinioProperties;
import com.zzh.noteflow.oss.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.oss.biz.factory.FileStrategyFactory;
import com.zzh.noteflow.oss.biz.service.impl.FileServiceImpl;
import com.zzh.noteflow.oss.biz.strategy.FileStrategy;
import com.zzh.noteflow.oss.biz.strategy.impl.AliyunOSSFileStrategy;
import com.zzh.noteflow.oss.biz.strategy.impl.MinioFileStrategy;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * noteflow-oss 零依赖核心单元测试：
 * 1. FileStrategyFactory 按 storage.type 路由 MinIO / Aliyun 策略，非法类型抛出 FILE_TYPE_NOT_ALLOWED；
 * 2. FileServiceImpl 委托底层策略上传至 noteflow 桶并封装 Response；
 * 3. MinioFileStrategy / AliyunOSSFileStrategy 校验空文件、生成随机对象名并兼容无后缀文件名。
 */
@ExtendWith(MockitoExtension.class)
class FileStrategyAndServiceTest {

    @Mock
    private MinioClient minioClient;

    @Mock
    private OSS ossClient;

    @Mock
    private FileStrategy mockFileStrategy;

    @Test
    void factory_shouldRouteByStrategyTypeAndRejectUnsupported() {
        FileStrategyFactory factory = new FileStrategyFactory();

        ReflectionTestUtils.setField(factory, "strategyType", "minio");
        assertInstanceOf(MinioFileStrategy.class, factory.getFileStrategy());

        ReflectionTestUtils.setField(factory, "strategyType", "aliyun");
        assertInstanceOf(AliyunOSSFileStrategy.class, factory.getFileStrategy());

        ReflectionTestUtils.setField(factory, "strategyType", "qiniu");
        BizException ex = assertThrows(BizException.class, factory::getFileStrategy);
        assertEquals(ResponseCodeEnum.FILE_TYPE_NOT_ALLOWED.getErrorCode(), ex.getErrorCode());
    }

    @Test
    void fileService_shouldDelegateUploadToConfiguredStrategy() {
        FileServiceImpl service = new FileServiceImpl();
        ReflectionTestUtils.setField(service, "fileStrategy", mockFileStrategy);

        MockMultipartFile file = new MockMultipartFile(
                "file", "cover.png", "image/png", "png-bytes".getBytes(StandardCharsets.UTF_8));
        when(mockFileStrategy.uploadFile(file, "noteflow"))
                .thenReturn("http://127.0.0.1:9000/noteflow/abc.png");

        Response<?> rsp = service.uploadFile(file);

        assertTrue(rsp.isSuccess());
        assertEquals("http://127.0.0.1:9000/noteflow/abc.png", rsp.getData());
        verify(mockFileStrategy).uploadFile(file, "noteflow");
    }

    @Test
    void minioStrategy_shouldUploadAndBuildAccessibleUrl_andHandleNoExtension() throws Exception {
        MinioProperties props = new MinioProperties();
        props.setEndpoint("http://127.0.0.1:9000");

        MinioFileStrategy strategy = new MinioFileStrategy();
        ReflectionTestUtils.setField(strategy, "minioClient", minioClient);
        ReflectionTestUtils.setField(strategy, "minioProperties", props);

        MockMultipartFile jpg = new MockMultipartFile(
                "file", "photo.jpg", "image/jpeg", "hello-minio".getBytes(StandardCharsets.UTF_8));
        String url = strategy.uploadFile(jpg, "noteflow");

        assertTrue(url.startsWith("http://127.0.0.1:9000/noteflow/"));
        assertTrue(url.endsWith(".jpg"));
        ArgumentCaptor<PutObjectArgs> captor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient).putObject(captor.capture());
        assertEquals("noteflow", captor.getValue().bucket());

        // 无后缀文件名不抛异常
        MockMultipartFile noExt = new MockMultipartFile(
                "file", "README", "text/plain", "plain".getBytes(StandardCharsets.UTF_8));
        String noExtUrl = strategy.uploadFile(noExt, "noteflow");
        assertTrue(noExtUrl.startsWith("http://127.0.0.1:9000/noteflow/"));

        // 空文件抛出 FILE_EMPTY
        MockMultipartFile empty = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);
        BizException ex = assertThrows(BizException.class, () -> strategy.uploadFile(empty, "noteflow"));
        assertEquals(ResponseCodeEnum.FILE_EMPTY.getErrorCode(), ex.getErrorCode());
    }

    @Test
    void aliyunStrategy_shouldUploadToConfiguredBucketAndRejectEmptyFile() {
        AliyunOSSProperties props = new AliyunOSSProperties();
        props.setBucketName("noteflow-prod");
        props.setEndpoint("oss-cn-shanghai.aliyuncs.com");

        AliyunOSSFileStrategy strategy = new AliyunOSSFileStrategy();
        ReflectionTestUtils.setField(strategy, "aliyunOSSProperties", props);
        ReflectionTestUtils.setField(strategy, "ossClient", ossClient);

        MockMultipartFile file = new MockMultipartFile(
                "file", "video.mp4", "video/mp4", "mp4-bytes".getBytes(StandardCharsets.UTF_8));
        String url = strategy.uploadFile(file, "ignored-bucket");

        assertTrue(url.startsWith("https://noteflow-prod.oss-cn-shanghai.aliyuncs.com/"));
        assertTrue(url.endsWith(".mp4"));
        verify(ossClient).putObject(eq("noteflow-prod"), endsWith(".mp4"), any(InputStream.class));

        BizException ex = assertThrows(BizException.class, () -> strategy.uploadFile(null, "noteflow"));
        assertEquals(ResponseCodeEnum.FILE_EMPTY.getErrorCode(), ex.getErrorCode());
    }
}
