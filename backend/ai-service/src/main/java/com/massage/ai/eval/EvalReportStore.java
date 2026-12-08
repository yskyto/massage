package com.massage.ai.eval;

import com.massage.ai.controller.eval.EvalController;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 评测报告存储（分层修复：文件 IO 从 EvalController 下沉）：
 * 扫描 report-dir 的 eval-report-*.md，按文件名时间倒序取最近一份并读取内容。
 * Controller 不再直接操作文件系统，本组件可独立单测。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EvalReportStore {

    private static final String REPORT_NAME_PATTERN = "eval-report-\\d{8}-\\d{6}\\.md";

    private final EvalProperties props;

    /**
     * 最近评测报告 {name, generatedAt, content}；目录不存在 / 无报告 / 读取失败返回 null。
     */
    public Map<String, Object> findLatest() {
        Path dir = Path.of(props.getReportDir());
        if (!Files.isDirectory(dir)) {
            return null;
        }
        try (var files = Files.list(dir)) {
            List<Path> reports = new ArrayList<>();
            files.filter(p -> p.getFileName().toString().matches(REPORT_NAME_PATTERN))
                    .forEach(reports::add);
            reports.sort(Comparator.comparing(Path::getFileName).reversed());
            if (reports.isEmpty()) {
                return null;
            }
            Path latest = reports.get(0);
            String name = latest.getFileName().toString();
            String generatedAt = name.replace("eval-report-", "").replace(".md", "")
                    .replaceFirst("(\\d{8})-(\\d{6})", "$1 $2");
            return Map.of(
                    "name", name,
                    "generatedAt", generatedAt,
                    "content", Files.readString(latest, StandardCharsets.UTF_8));
        } catch (IOException e) {
            log.warn("[AI-EVAL] 报告读取失败 err={}", e.getMessage());
            return null;
        }
    }
}
