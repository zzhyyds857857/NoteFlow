package com.zzh.xiaohashu.kv.biz.domain.repository;

import com.zzh.xiaohashu.kv.biz.domain.dataobject.NoteContentDO;
import org.springframework.data.cassandra.repository.CassandraRepository;

import java.util.UUID;

public interface NoteContentRepository extends CassandraRepository<NoteContentDO, UUID> {
    //CassandraRepository: 这是SpringDataCassandra提供的一个泛型接口，它为Cassandra数据库提供了CRUD（创建、读取、更新、删除）和其他一些基本的操作方法
    //NoteContentDO：数据库交互时使用的数据对象类型 UUID: NoteContentDO 对象的主键类型
}
