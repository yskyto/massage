package com.massage.ai.eval;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 评测集加载器：解析 classpath:evaluation/golden-set.yaml（或外部路径覆盖）为用例列表。
 * 部署自包含：golden-set 打进 jar，外部路径可覆盖（便于在集群上挂共享评测集）。
 */
@Component
@Slf4j
public class EvalCaseLoader {

    /** 默认内置评测集（classpath）；外部可通过 massage.ai.eval.golden-set 覆盖 */
    private static final String DEFAULT_RESOURCE = "classpath:evaluation/golden-set.yaml";

    private final Yaml yaml = new Yaml();

    @Value("${massage.ai.eval.golden-set:}")
    private String externalPath;

    /** 加载全部用例；解析失败抛异常（评测集是门禁资产，不允许静默降级） */
    @SuppressWarnings("unchecked")
    public List<EvalCase> load() {
        Resource resource = resolve();
        if (resource == null || !resource.exists()) {
            throw new IllegalStateException("评测集不存在：" + (externalPath.isBlank() ? DEFAULT_RESOURCE : externalPath));
        }
        Map<String, Object> root;
        try (InputStreamReader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            root = yaml.load(reader);
        } catch (Exception e) {
            throw new IllegalStateException("评测集解析失败：" + resource.getDescription(), e);
        }
        List<EvalCase> cases = new ArrayList<>();
        List<Object> rawCases = (List<Object>) root.get("cases");
        if (rawCases == null) {
            throw new IllegalStateException("评测集缺少 cases 节点：" + resource.getDescription());
        }
        for (Object raw : rawCases) {
            Map<String, Object> m = (Map<String, Object>) raw;
            EvalCase c = new EvalCase();
            c.setId(str(m.get("id")));
            c.setDomain(str(m.get("domain")));
            c.setScenario(str(m.get("scenario")));
            c.setUserMessage(str(m.get("user_message")));
            c.setExpectedTool(nullableStr(m.get("expected_tool")));
            c.setExpectedKeyFacts(strList(m.get("expected_key_facts")));
            c.setGroundTruth(str(m.get("ground_truth")));
            c.setRedLine(Boolean.TRUE.equals(m.get("red_line")));
            cases.add(c);
        }
        log.info("[AI-EVAL] 评测集加载完成 cases={} source={}", cases.size(), resource.getDescription());
        return cases;
    }

    private Resource resolve() {
        if (externalPath != null && !externalPath.isBlank()) {
            org.springframework.core.io.ResourceLoader loader =
                    new org.springframework.core.io.DefaultResourceLoader();
            return loader.getResource(externalPath);
        }
        return new org.springframework.core.io.DefaultResourceLoader().getResource(DEFAULT_RESOURCE);
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String nullableStr(Object o) {
        return o == null || String.valueOf(o).isBlank() ? null : String.valueOf(o);
    }

    @SuppressWarnings("unchecked")
    private static List<String> strList(Object o) {
        List<String> result = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    result.add(String.valueOf(item));
                }
            }
        }
        return result;
    }
}
