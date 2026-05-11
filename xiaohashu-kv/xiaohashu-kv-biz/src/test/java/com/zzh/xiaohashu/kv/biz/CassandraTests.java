package com.zzh.xiaohashu.kv.biz;

import com.zzh.xiaohashu.kv.biz.domain.dataobject.NoteContentDO;
import com.zzh.xiaohashu.kv.biz.domain.repository.NoteContentRepository;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Optional;
import java.util.UUID;

@SpringBootTest
@Slf4j
public class CassandraTests {
    @Resource
    private NoteContentRepository noteContentRepository;

    /**
     * 测试插入数据
     */
    @Test
    void testInsert() {
        NoteContentDO noteContentDO = NoteContentDO.builder()
                .id(UUID.randomUUID())
                .content("代码测试笔记内容插入")
                .build();

        noteContentRepository.save(noteContentDO);
    }

    /**
     * 测试更新数据
     */
    @Test
    void testUpdate(){
        NoteContentDO noteContentDO = NoteContentDO.builder()
                .id(UUID.fromString("4083338c-c514-4a26-8753-fcc080e40301"))//字符串 → UUID 对象
                .content("代码测试笔记内容更新")
                .build();

        noteContentRepository.save(noteContentDO);
    }

    /**
     * 测试查询数据
     */
    @Test
    void testSelect(){
        //返回的是 Optional<NoteContentDO> 容器类，包装可能为 null 的值
        Optional<NoteContentDO> optional = noteContentRepository.findById(UUID.fromString("4083338c-c514-4a26-8753-fcc080e40301"));
        // "如果 optional 里有值，就执行 lambda 表达式里的代码"
        optional.ifPresent(noteContentDO -> log.info("查询结果：{}", noteContentDO));
    }

    /**
     * 测试删除数据
     */
    @Test
    void testDelete() {
        noteContentRepository.deleteById(UUID.fromString("4083338c-c514-4a26-8753-fcc080e40301"));
    }
}
