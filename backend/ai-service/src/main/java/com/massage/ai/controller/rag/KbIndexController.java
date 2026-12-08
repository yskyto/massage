package com.massage.ai.controller.rag;

import com.massage.ai.rag.KbIndexService;
import com.massage.ai.rag.KbIndexService.IndexResultModel;
import com.massage.ai.rag.KbSourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 知识库索引运营端点（离线侧触发入口）。
 * <p>安全约定：生产环境仅内网可达 / 网关鉴权（运营后台或定时任务触发），不得暴露公网。
 * 索引是低频率操作（文档更新时触发），不进客服对话主链路。
 * 分层：索引与查询逻辑在 KbIndexService / KbSourceService，本层仅鉴权与转发。
 */
@RestController
@RequestMapping("/ai/kb")
@RequiredArgsConstructor
public class KbIndexController {

    private final KbIndexService kbIndexService;
    private final KbSourceService kbSourceService;

    /** 索引内置最小示例库（链路验证用） */
    @PostMapping("/index/sample")
    public Map<String, Object> indexSample() {
        IndexResultModel result = kbIndexService.indexSample();
        return Map.of("ok", true, "source", result.source(), "chunks", result.chunks(),
                "dimension", result.dimension(), "mysqlVersion", result.mysqlVersion());
    }

    /** 索引一份文档：{source: 来源标识, text: 全文} */
    @PostMapping("/index")
    public Map<String, Object> index(@RequestBody KbIndexRequestModel request) {
        IndexResultModel result = kbIndexService.indexDocument(request.source(), request.text());
        return Map.of("ok", true, "source", result.source(), "chunks", result.chunks(),
                "dimension", result.dimension(), "mysqlVersion", result.mysqlVersion());
    }

    /** 已索引文档清单（管理台展示）：MySQL 按 source 聚合 + Qdrant collection 统计 */
    @GetMapping("/list")
    public Map<String, Object> list() {
        return kbSourceService.list();
    }

    /** 某来源的全部 chunk 明细（管理台查看每条数据） */
    @GetMapping("/chunks")
    public Map<String, Object> chunks(@RequestParam String source,
                                      @RequestParam(defaultValue = "0") int offset,
                                      @RequestParam(defaultValue = "200") int limit) {
        return kbSourceService.chunks(source, offset, limit);
    }

    public record KbIndexRequestModel(String source, String text) {
    }
}
