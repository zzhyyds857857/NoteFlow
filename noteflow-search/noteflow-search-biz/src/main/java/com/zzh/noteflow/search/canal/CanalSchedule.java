package com.zzh.noteflow.search.canal;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import com.alibaba.otter.canal.protocol.exception.CanalClientException;


import com.google.common.collect.Maps;
import com.google.protobuf.InvalidProtocolBufferException;
import com.zzh.framework.common.eumns.StatusEnum;
import com.zzh.noteflow.search.domain.mapper.SelectMapper;
import com.zzh.noteflow.search.enums.NoteStatusEnum;
import com.zzh.noteflow.search.enums.NoteVisibleEnum;
import com.zzh.noteflow.search.index.NoteIndex;
import com.zzh.noteflow.search.index.UserIndex;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

import org.elasticsearch.action.bulk.BulkRequest;
import org.elasticsearch.action.delete.DeleteRequest;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * @author zzh
 * @description 定时任务，用于消费 canal 推送的数据
 * @date 2023/10/23 16:09
 */
@Component
@ConditionalOnProperty(prefix = CanalProperties.PREFIX, name = "enabled", havingValue = "true")
@Slf4j
public class CanalSchedule implements Runnable {//实现 Runnable = 定义一个任务

    @Resource
    private CanalProperties canalProperties;
    @Resource
    private CanalConnector canalConnector;
    @Resource
    private RestHighLevelClient restHighLevelClient;
    @Resource
    private SelectMapper selectMapper;

    @Override
    @Scheduled(fixedDelay = 100) // 让 Spring 每隔 100ms 被执行一次自动执行一次数据拉取与消费 底层创建了线程调用 run
    public void run() {
        // 初始化这批数据的唯一编号 -1 表示未开始或未获取到数据
        long batchId = -1;
        try {
            // 从 canalConnector 获取批量消息，返回的数据量由 batchSize 控制，若不足，则拉取已有的
            Message message = canalConnector.getWithoutAck(canalProperties.getBatchSize());

            // 获取当前拉取消息的批次 ID
            batchId = message.getId();

            // 获取当前批次中的数据条数 这一批里有多少条 binlog 事件（Entry）
            long size = message.getEntries().size();
            if (batchId == -1 || size == 0) {
                try {
                    // 拉取数据为空，休眠 1s, 防止频繁拉取
                    TimeUnit.SECONDS.sleep(1);
                } catch (InterruptedException e) {}
            } else {
                // 如果当前批次有数据，打印这批次中的数据条目
                processEntry(message.getEntries());
            }

            // 对当前批次的消息进行 ack 确认，表示该批次的数据已经被成功消费
            canalConnector.ack(batchId);
        } catch (CanalClientException e) {
            log.error("Canal 连接或拉取异常，准备退避重连", e);
            reconnectCanal();
        } catch (Exception e) {
            log.error("消费 Canal 批次数据异常", e);
            // 如果出现异常，需要进行数据回滚，以便重新消费这批次的数据
            if (batchId != -1) {
                try {
                    canalConnector.rollback(batchId);
                } catch (Exception rollbackEx) {
                    log.warn("Canal 回滚批次 {} 异常，准备退避重连: {}", batchId, rollbackEx.getMessage());
                    reconnectCanal();
                }
            }
        }
    }

    /**
     * Canal 断线退避重连兜底：断开旧连接 -> 退避等待 -> 重新连接并恢复订阅与位点
     */
    void reconnectCanal() {
        try {
            canalConnector.disconnect();
        } catch (Exception disconnectEx) {
            log.debug("断开 Canal 旧连接时忽略异常: {}", disconnectEx.getMessage());
        }

        long backoffMs = canalProperties.getReconnectIntervalMs();
        if (backoffMs > 0) {
            sleepMillis(backoffMs);
        }

        try {
            canalConnector.connect();
            canalConnector.subscribe(canalProperties.getSubscribe());
            canalConnector.rollback();
            log.info("==> Canal 断线重连成功，已恢复订阅: {}", canalProperties.getSubscribe());
        } catch (Exception reconnectEx) {
            log.error("Canal 断线重连失败，将在下一次调度继续重试", reconnectEx);
        }
    }

    void sleepMillis(long millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 处理这一批次数据
     * @param entrys
     * @return
     */
    //接收一批 binlog 数据 一个 Entry = 一条 MySQL 变更
    private void processEntry(List<CanalEntry.Entry> entrys) throws Exception {
        // 循环处理批次数据
        for (CanalEntry.Entry entry : entrys) {
            // 只处理 ROWDATA 行数据类型的 Entry，过滤事务
            if (entry.getEntryType() == CanalEntry.EntryType.ROWDATA) {
                // 获取事件类型（如：INSERT、UPDATE、DELETE 等等）
                CanalEntry.EventType eventType = entry.getHeader().getEventType();
                // 获取数据库名称
                String database = entry.getHeader().getSchemaName();
                // 获取表名称
                String table = entry.getHeader().getTableName();

                // 解析出 RowChange 对象，包含 RowData变更前后的所有行数据 storeValue：二进制数据（存了变更前后的值）
                CanalEntry.RowChange rowChange = CanalEntry.RowChange.parseFrom(entry.getStoreValue());

                // 遍历所有行数据（RowData）
                for (CanalEntry.RowData rowData : rowChange.getRowDatasList()) {
                    // 获取行中所有列的最新值（AfterColumns）
                    //Column
                    //  ├─ name    = "age"        字段名
                    //  ├─ value   = "21"         值
                    //  ├─ isKey   = false        是否主键
                    //  └─ updated = true         是否被修改
                    List<CanalEntry.Column> columns = rowData.getAfterColumnsList();

                    // 将列数据解析为 Map，方便后续处理
                    Map<String, Object> columnMap = parseColumns2Map(columns);

                    // 自定义处理
                    log.info("EventType: {}, Database: {}, Table: {}, Columns: {}", eventType, database, table, columnMap);

                    processEvent(columnMap,table,eventType);
                }
            }
        }
    }

    private void processEvent(Map<String, Object> columnMap, String table, CanalEntry.EventType eventType) throws Exception {
        switch (table){
            case "t_note" -> handleNoteEvent(columnMap, eventType);
            case "t_user" -> handleUserEvent(columnMap, eventType);
            default -> log.warn("Table: {} not support", table);
        }
    }

    private void handleNoteEvent(Map<String, Object> columnMap, CanalEntry.EventType eventType) throws Exception {
        // 获取笔记 ID
        Long noteId = Long.parseLong(columnMap.get("id").toString());

        // 不同的事件，处理逻辑不同
        switch (eventType) {
            case INSERT -> syncNoteIndex(noteId); // 记录新增事件
            case UPDATE -> { // 记录更新事件
                Integer status = Integer.parseInt(columnMap.get("status").toString());
                Integer visible = Integer.parseInt(columnMap.get("visible").toString());
                if(Objects.equals(status, NoteStatusEnum.NORMAL.getCode())
                        &&Objects.equals(visible, NoteVisibleEnum.PUBLIC.getCode())){
                    syncNoteIndex(noteId);
                } else if (Objects.equals(status, NoteStatusEnum.DELETED.getCode())
                        ||Objects.equals(status, NoteStatusEnum.DOWNED.getCode())
                        ||Objects.equals(visible, NoteVisibleEnum.PRIVATE.getCode())) {
                    // 删除笔记文档
                    deleteNoteDocument(String.valueOf(noteId));
                }
            }
            default -> log.warn("Unhandled event type for t_note: {}", eventType);
        }
    }

    /**
     * 删除指定 ID 的笔记文档
     * @param documentId
     * @throws IOException
     */
    private void deleteNoteDocument(String documentId) throws IOException {
        // 创建删除请求对象，指定索引名称和文档 ID
        DeleteRequest deleteRequest = new DeleteRequest(NoteIndex.NAME, documentId);
        // 执行删除操作，将指定文档从 Elasticsearch 索引中删除
        restHighLevelClient.delete(deleteRequest, RequestOptions.DEFAULT);
    }

    /**
     * 同步笔记索引
     * @param noteId
     * @throws Exception
     */
    private void syncNoteIndex(Long noteId) throws Exception {
        // 从数据库查询 Elasticsearch 索引数据
        List<Map<String, Object>> result = selectMapper.selectEsNoteIndexData(noteId, null);

        // 遍历查询结果，将每条记录同步到 Elasticsearch
        for (Map<String, Object> recordMap : result) {
            // 创建索引请求对象，指定索引名称
            IndexRequest indexRequest = new IndexRequest(NoteIndex.NAME);
            // 设置文档的 ID，使用记录中的主键 “id” 字段值
            indexRequest.id((String.valueOf(recordMap.get(NoteIndex.FIELD_NOTE_ID))));
            // 设置文档的内容，使用查询结果的记录数据
            indexRequest.source(recordMap);
            // 将数据写入 Elasticsearch 索引
            restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
        }
    }

    /**
     * 处理用户事件
     * @param columnMap
     * @param eventType
     * @throws IOException
     */
    private void handleUserEvent(Map<String, Object> columnMap, CanalEntry.EventType eventType) throws IOException {
        long userId = Long.parseLong(columnMap.get("id").toString());
        // 不同的事件，处理逻辑不同
        switch (eventType){
            case INSERT -> syncUserIndex(userId);// 记录新增事件
            case UPDATE -> {// 记录更新事件
                // 用户变更后的状态
                Integer status = Integer.parseInt(columnMap.get("status").toString());
                // 逻辑删除
                Integer isDeleted = Integer.parseInt(columnMap.get("is_deleted").toString());

                if (Objects.equals(status, StatusEnum.ENABLE.getValue())
                        && Objects.equals(isDeleted, 0)) { // 用户状态为已启用，并且未被逻辑删除
                    // 更新用户索引、笔记索引
                    syncNotesIndexAndUserIndex(userId);
                } else if (Objects.equals(status, StatusEnum.DISABLED.getValue()) // 用户状态为禁用
                        || Objects.equals(isDeleted, 1)) { // 被逻辑删除
                    // 删除用户文档
                    deleteUserDocument(String.valueOf(userId));
                }
            }
            default -> log.warn("Unhandled event type for t_user: {}", eventType);
        }
    }

    /**
     * 删除指定 ID 的用户文档
     * @param documentId
     * @throws Exception
     */
    private void deleteUserDocument(String documentId) throws IOException {
        // 创建删除请求对象，指定索引名称和文档 ID
        DeleteRequest deleteRequest = new DeleteRequest(UserIndex.NAME, documentId);
        // 执行删除操作，将指定文档从 Elasticsearch 索引中删除
        restHighLevelClient.delete(deleteRequest, RequestOptions.DEFAULT);
    }

    /**
     * 同步用户索引、笔记索引（可能是多条）
     * @param userId
     */
    private void syncNotesIndexAndUserIndex(long userId) throws IOException {
        // 创建一个 BulkRequest
        BulkRequest bulkRequest = new BulkRequest();

        // 1. 用户索引
        List<Map<String, Object>> userResult = selectMapper.selectEsUserIndexData(userId);

        // 遍历查询结果，将每条记录同步到 Elasticsearch
        for (Map<String, Object> recordMap : userResult) {
            // 创建索引请求对象，指定索引名称
            IndexRequest indexRequest = new IndexRequest(UserIndex.NAME);
            // 设置文档的 ID，使用记录中的主键 “id” 字段值
            indexRequest.id((String.valueOf(recordMap.get(UserIndex.FIELD_USER_ID))));
            // 设置文档的内容，使用查询结果的记录数据
            indexRequest.source(recordMap);
            // 将每个 IndexRequest 加入到 BulkRequest
            bulkRequest.add(indexRequest);
        }

        // 2. 笔记索引
        List<Map<String, Object>> noteResult = selectMapper.selectEsNoteIndexData(null, userId);
        for (Map<String, Object> recordMap : noteResult) {
            // 创建索引请求对象，指定索引名称
            IndexRequest indexRequest = new IndexRequest(NoteIndex.NAME);
            // 设置文档的 ID，使用记录中的主键 “id” 字段值
            indexRequest.id((String.valueOf(recordMap.get(NoteIndex.FIELD_NOTE_ID))));
            // 设置文档的内容，使用查询结果的记录数据
            indexRequest.source(recordMap);
            // 将每个 IndexRequest 加入到 BulkRequest
            bulkRequest.add(indexRequest);
        }

        // 执行批量请求
        restHighLevelClient.bulk(bulkRequest, RequestOptions.DEFAULT);
    }

    /**
     * 同步用户索引
     * @param userId
     * @throws IOException
     */
    private void syncUserIndex(long userId) throws IOException {
        // 1. 同步用户索引
        List<Map<String, Object>> userResult = selectMapper.selectEsUserIndexData(userId);

        // 遍历查询结果，将每条记录同步到 Elasticsearch
        for (Map<String, Object> recordMap : userResult) {
            // 创建索引请求对象，指定索引名称
            IndexRequest indexRequest = new IndexRequest(UserIndex.NAME);
            // 设置文档的 ID，使用记录中的主键 “id” 字段值
            indexRequest.id((String.valueOf(recordMap.get(UserIndex.FIELD_USER_ID))));
            // 设置文档的内容，使用查询结果的记录数据
            indexRequest.source(recordMap);
            // 将数据写入 Elasticsearch 索引
            restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
        }
    }

    private Map<String, Object> parseColumns2Map(List<CanalEntry.Column> columns) {
        Map<String, Object> map = Maps.newHashMap();
        columns.forEach(column -> {
            if (Objects.isNull(column)) return;
            map.put(column.getName(), column.getValue());
        });
        return map;
    }


}