package com.zzh.noteflow.search.canal;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import com.alibaba.otter.canal.protocol.exception.CanalClientException;
import com.zzh.framework.common.eumns.StatusEnum;
import com.zzh.noteflow.search.domain.mapper.SelectMapper;
import com.zzh.noteflow.search.enums.NoteStatusEnum;
import com.zzh.noteflow.search.enums.NoteVisibleEnum;
import com.zzh.noteflow.search.index.NoteIndex;
import com.zzh.noteflow.search.index.UserIndex;
import org.elasticsearch.action.bulk.BulkRequest;
import org.elasticsearch.action.delete.DeleteRequest;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CanalSchedule 增量同步核心逻辑零依赖单元测试：
 * 1. t_note INSERT / UPDATE(正常公开) 同步 ES 笔记索引；UPDATE(删除/下架/转私密) 删除 ES 笔记文档；
 * 2. t_user UPDATE(启用未删) 通过 BulkRequest 同时刷新用户索引与该作者名下笔记索引；禁用/逻辑删除时删除用户文档；
 * 3. 处理成功 ack(batchId)，消费异常时 rollback(batchId) 防止漏同步。
 */
@ExtendWith(MockitoExtension.class)
class CanalScheduleTest {

    @Mock
    private CanalProperties canalProperties;

    @Mock
    private CanalConnector canalConnector;

    @Mock
    private RestHighLevelClient restHighLevelClient;

    @Mock
    private SelectMapper selectMapper;

    @InjectMocks
    private CanalSchedule canalSchedule;

    @BeforeEach
    void setUp() {
        when(canalProperties.getBatchSize()).thenReturn(100);
    }

    private CanalEntry.Entry buildRowEntry(String table, CanalEntry.EventType eventType, Map<String, String> afterColumns) {
        CanalEntry.RowData.Builder rowDataBuilder = CanalEntry.RowData.newBuilder();
        afterColumns.forEach((k, v) -> rowDataBuilder.addAfterColumns(
                CanalEntry.Column.newBuilder().setName(k).setValue(v).build()));

        CanalEntry.RowChange rowChange = CanalEntry.RowChange.newBuilder()
                .setEventType(eventType)
                .addRowDatas(rowDataBuilder.build())
                .build();

        CanalEntry.Header header = CanalEntry.Header.newBuilder()
                .setSchemaName("noteflow")
                .setTableName(table)
                .setEventType(eventType)
                .build();

        return CanalEntry.Entry.newBuilder()
                .setEntryType(CanalEntry.EntryType.ROWDATA)
                .setHeader(header)
                .setStoreValue(rowChange.toByteString())
                .build();
    }

    @Test
    void run_onNoteInsertAndPrivateUpdate_shouldIndexThenDeleteAndAck() throws Exception {
        CanalEntry.Entry insertNote = buildRowEntry("t_note", CanalEntry.EventType.INSERT, Map.of("id", "1001"));
        CanalEntry.Entry privateNote = buildRowEntry("t_note", CanalEntry.EventType.UPDATE, Map.of(
                "id", "1002",
                "status", String.valueOf(NoteStatusEnum.NORMAL.getCode()),
                "visible", String.valueOf(NoteVisibleEnum.PRIVATE.getCode())
        ));
        Message message = new Message(42L, List.of(insertNote, privateNote));
        when(canalConnector.getWithoutAck(100)).thenReturn(message);
        when(selectMapper.selectEsNoteIndexData(1001L, null)).thenReturn(List.of(
                Map.of(NoteIndex.FIELD_NOTE_ID, 1001L, NoteIndex.FIELD_NOTE_TITLE, "春日露营")
        ));

        canalSchedule.run();

        ArgumentCaptor<IndexRequest> indexCaptor = ArgumentCaptor.forClass(IndexRequest.class);
        verify(restHighLevelClient).index(indexCaptor.capture(), eq(RequestOptions.DEFAULT));
        assertEquals(NoteIndex.NAME, indexCaptor.getValue().index());
        assertEquals("1001", indexCaptor.getValue().id());

        ArgumentCaptor<DeleteRequest> deleteCaptor = ArgumentCaptor.forClass(DeleteRequest.class);
        verify(restHighLevelClient).delete(deleteCaptor.capture(), eq(RequestOptions.DEFAULT));
        assertEquals(NoteIndex.NAME, deleteCaptor.getValue().index());
        assertEquals("1002", deleteCaptor.getValue().id());

        verify(canalConnector).ack(42L);
        verify(canalConnector, never()).rollback(anyLong());
    }

    @Test
    void run_onUserUpdateEnabledAndDisabled_shouldBulkSyncOrDeleteUserDoc() throws Exception {
        CanalEntry.Entry enabledUser = buildRowEntry("t_user", CanalEntry.EventType.UPDATE, Map.of(
                "id", "2001",
                "status", String.valueOf(StatusEnum.ENABLE.getValue()),
                "is_deleted", "0"
        ));
        CanalEntry.Entry deletedUser = buildRowEntry("t_user", CanalEntry.EventType.UPDATE, Map.of(
                "id", "2002",
                "status", String.valueOf(StatusEnum.ENABLE.getValue()),
                "is_deleted", "1"
        ));
        Message message = new Message(99L, List.of(enabledUser, deletedUser));
        when(canalConnector.getWithoutAck(100)).thenReturn(message);
        when(selectMapper.selectEsUserIndexData(2001L)).thenReturn(List.of(
                Map.of(UserIndex.FIELD_USER_ID, 2001L, UserIndex.FIELD_USER_NICKNAME, "新昵称")
        ));
        when(selectMapper.selectEsNoteIndexData(null, 2001L)).thenReturn(List.of(
                Map.of(NoteIndex.FIELD_NOTE_ID, 5001L, NoteIndex.FIELD_NOTE_NICKNAME, "新昵称"),
                Map.of(NoteIndex.FIELD_NOTE_ID, 5002L, NoteIndex.FIELD_NOTE_NICKNAME, "新昵称")
        ));

        canalSchedule.run();

        ArgumentCaptor<BulkRequest> bulkCaptor = ArgumentCaptor.forClass(BulkRequest.class);
        verify(restHighLevelClient).bulk(bulkCaptor.capture(), eq(RequestOptions.DEFAULT));
        // 1 条用户索引 + 2 条名下笔记索引
        assertEquals(3, bulkCaptor.getValue().numberOfActions());

        ArgumentCaptor<DeleteRequest> deleteCaptor = ArgumentCaptor.forClass(DeleteRequest.class);
        verify(restHighLevelClient).delete(deleteCaptor.capture(), eq(RequestOptions.DEFAULT));
        assertEquals(UserIndex.NAME, deleteCaptor.getValue().index());
        assertEquals("2002", deleteCaptor.getValue().id());

        verify(canalConnector).ack(99L);
    }

    @Test
    void run_whenEsThrowsException_shouldRollbackBatchWithoutAck() throws Exception {
        CanalEntry.Entry insertNote = buildRowEntry("t_note", CanalEntry.EventType.INSERT, Map.of("id", "3001"));
        Message message = new Message(77L, List.of(insertNote));
        when(canalConnector.getWithoutAck(100)).thenReturn(message);
        when(selectMapper.selectEsNoteIndexData(3001L, null)).thenReturn(List.of(
                Map.of(NoteIndex.FIELD_NOTE_ID, 3001L)
        ));
        when(restHighLevelClient.index(any(IndexRequest.class), eq(RequestOptions.DEFAULT)))
                .thenThrow(new IOException("ES timeout"));

        canalSchedule.run();

        verify(canalConnector).rollback(77L);
        verify(canalConnector, never()).ack(anyLong());
    }

    @Test
    void run_whenCanalClientDisconnected_shouldDisconnectAndReconnectWithSubscribe() {
        when(canalProperties.getReconnectIntervalMs()).thenReturn(0L);
        when(canalProperties.getSubscribe()).thenReturn("noteflow\\.t_note,noteflow\\.t_user");
        when(canalConnector.getWithoutAck(100)).thenThrow(new CanalClientException("connection reset"));

        canalSchedule.run();

        verify(canalConnector).disconnect();
        verify(canalConnector).connect();
        verify(canalConnector).subscribe("noteflow\\.t_note,noteflow\\.t_user");
        verify(canalConnector).rollback();
        verify(canalConnector, never()).ack(anyLong());
    }
}
