package com.zzh.noteflow.search.service.impl;

import com.zzh.framework.common.constant.DateConstants;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.search.domain.mapper.SelectMapper;
import com.zzh.noteflow.search.dto.RebuildNoteDocumentReqDTO;
import com.zzh.noteflow.search.enums.NotePublishTimeRangeEnum;
import com.zzh.noteflow.search.enums.NoteSortTypeEnum;
import com.zzh.noteflow.search.index.NoteIndex;
import com.zzh.noteflow.search.model.dto.SearchNoteReqDTO;
import com.zzh.noteflow.search.model.vo.SearchNoteRspVO;
import org.apache.lucene.search.TotalHits;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.common.text.Text;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.SearchHits;
import org.elasticsearch.search.fetch.subphase.highlight.HighlightField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * noteflow-search NoteServiceImpl 零依赖单元测试：
 * 1. 关键词检索：验证 multi_match + function_score 综合排序、高亮标题拼装与计数格式化；
 * 2. 首页发现流（空关键词 + 类型/时间过滤 + 指定最新排序）：验证 match_all 与过滤/排序 DSL 拼装、不开启高亮；
 * 3. rebuildDocument：回查数据库并写入 ES 笔记索引。
 */
@ExtendWith(MockitoExtension.class)
class SearchNoteServiceImplTest {

    @Mock
    private RestHighLevelClient restHighLevelClient;

    @Mock
    private SelectMapper selectMapper;

    @InjectMocks
    private NoteServiceImpl noteService;

    @Test
    void searchNote_withKeywordAndDefaultSort_shouldBuildFunctionScoreAndHighlightTitle() throws Exception {
        SearchResponse mockResponse = mock(SearchResponse.class);
        SearchHit mockHit = mock(SearchHit.class);
        String updateTimeStr = LocalDateTime.now().minusMinutes(5).format(DateConstants.DATE_FORMAT_Y_M_D_H_M_S);

        Map<String, Object> source = Map.of(
                NoteIndex.FIELD_NOTE_ID, 10001L,
                NoteIndex.FIELD_NOTE_COVER, "https://cdn.example.com/cover.png",
                NoteIndex.FIELD_NOTE_TITLE, "咖啡拉花教程",
                NoteIndex.FIELD_NOTE_AVATAR, "https://cdn.example.com/a.png",
                NoteIndex.FIELD_NOTE_NICKNAME, "咖啡师",
                NoteIndex.FIELD_NOTE_UPDATE_TIME, updateTimeStr,
                NoteIndex.FIELD_NOTE_LIKE_TOTAL, 12000,
                NoteIndex.FIELD_NOTE_COMMENT_TOTAL, 35,
                NoteIndex.FIELD_NOTE_COLLECT_TOTAL, 260
        );
        when(mockHit.getSourceAsMap()).thenReturn(source);
        when(mockHit.getSourceAsString()).thenReturn("{}");
        HighlightField highlightField = new HighlightField(NoteIndex.FIELD_NOTE_TITLE,
                new Text[]{new Text("<strong>咖啡</strong>拉花教程")});
        when(mockHit.getHighlightFields()).thenReturn(Map.of(NoteIndex.FIELD_NOTE_TITLE, highlightField));

        SearchHits searchHits = new SearchHits(
                new SearchHit[]{mockHit},
                new TotalHits(1L, TotalHits.Relation.EQUAL_TO),
                1.0f
        );
        when(mockResponse.getHits()).thenReturn(searchHits);
        when(restHighLevelClient.search(any(SearchRequest.class), eq(RequestOptions.DEFAULT))).thenReturn(mockResponse);

        PageResponse<SearchNoteRspVO> rsp = noteService.searchNote(SearchNoteReqDTO.builder()
                .keyword("咖啡")
                .pageNo(1)
                .build());

        assertTrue(rsp.isSuccess());
        assertEquals(1L, rsp.getTotalCount());
        assertEquals(1, rsp.getData().size());
        SearchNoteRspVO item = rsp.getData().get(0);
        assertEquals(10001L, item.getNoteId());
        assertEquals("<strong>咖啡</strong>拉花教程", item.getTitle());
        assertEquals("<strong>咖啡</strong>拉花教程", item.getHighlightTitle());
        assertEquals("1.2万", item.getLikeTotal());

        ArgumentCaptor<SearchRequest> reqCaptor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(restHighLevelClient).search(reqCaptor.capture(), eq(RequestOptions.DEFAULT));
        String dsl = reqCaptor.getValue().source().toString();
        assertTrue(dsl.contains("function_score"), "默认综合排序应使用 function_score");
        assertTrue(dsl.contains("multi_match"), "非空关键词应使用 multi_match");
        assertTrue(dsl.contains("highlight"), "非空关键词应启用高亮");
    }

    @Test
    void searchNote_withBlankKeywordAndFilters_shouldUseMatchAllAndLatestSortWithoutHighlight() throws Exception {
        SearchResponse mockResponse = mock(SearchResponse.class);
        SearchHits emptyHits = new SearchHits(
                new SearchHit[0],
                new TotalHits(0L, TotalHits.Relation.EQUAL_TO),
                0.0f
        );
        when(mockResponse.getHits()).thenReturn(emptyHits);
        when(restHighLevelClient.search(any(SearchRequest.class), eq(RequestOptions.DEFAULT))).thenReturn(mockResponse);

        PageResponse<SearchNoteRspVO> rsp = noteService.searchNote(SearchNoteReqDTO.builder()
                .keyword("")
                .pageNo(2)
                .type(0)
                .sort(NoteSortTypeEnum.LATEST.getCode())
                .publishTimeRange(NotePublishTimeRangeEnum.WEEK.getCode())
                .build());

        assertTrue(rsp.isSuccess());
        assertEquals(0L, rsp.getTotalCount());

        ArgumentCaptor<SearchRequest> reqCaptor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(restHighLevelClient).search(reqCaptor.capture(), eq(RequestOptions.DEFAULT));
        String dsl = reqCaptor.getValue().source().toString();
        assertTrue(dsl.contains("match_all"), "空关键词发现流应走 match_all");
        assertTrue(dsl.contains(NoteIndex.FIELD_NOTE_TYPE), "应包含笔记类型过滤");
        assertTrue(dsl.contains(NoteIndex.FIELD_NOTE_CREATE_TIME), "应包含时间范围与最新排序");
        assertFalse(dsl.contains("highlight"), "空关键词不应开启高亮");
        assertEquals(10, reqCaptor.getValue().source().from());
    }

    @Test
    void rebuildDocument_shouldIndexNoteRecordFromDatabase() throws Exception {
        when(selectMapper.selectEsNoteIndexData(555L, null)).thenReturn(List.of(
                Map.of(NoteIndex.FIELD_NOTE_ID, 555L, NoteIndex.FIELD_NOTE_TITLE, "重建笔记")
        ));

        Response<Long> rsp = noteService.rebuildDocument(RebuildNoteDocumentReqDTO.builder().id(555L).build());

        assertTrue(rsp.isSuccess());
        ArgumentCaptor<IndexRequest> captor = ArgumentCaptor.forClass(IndexRequest.class);
        verify(restHighLevelClient).index(captor.capture(), eq(RequestOptions.DEFAULT));
        assertEquals(NoteIndex.NAME, captor.getValue().index());
        assertEquals("555", captor.getValue().id());
    }
}
