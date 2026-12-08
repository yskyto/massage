package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.RegionDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端省市区县字典（数据在 ops-service 领域，本服务聚合 + 鉴权）。
 * 三级级联：省（parentCode=""）→ 市 → 区县；供技师/门店表单选择城市编码。
 * 权限点：region:list 省市区县字典查看（角色 1/2 默认持有）。
 */
@RestController
@RequestMapping("/admin/regions")
@RequiredArgsConstructor
public class AdminRegionController {

    private static final String PERM_REGION_LIST = "region:list";

    private final OpsFeignFacade opsFeignFacade;

    /** 按上级行政区划代码查询直接子级（parentCode 为空返回省级） */
    @RequirePerm(PERM_REGION_LIST)
    @GetMapping("/children")
    public MassageResult<List<RegionDTO>> listChildren(@RequestParam(value = "parentCode", defaultValue = "") String parentCode) {
        return opsFeignFacade.listRegionChildren(parentCode);
    }

    /** 按行政区划代码查询单条（回显：code -> 名称 + 上级） */
    @RequirePerm(PERM_REGION_LIST)
    @GetMapping("/{code}")
    public MassageResult<RegionDTO> getByCode(@PathVariable("code") String code) {
        return opsFeignFacade.getRegionByCode(code);
    }

    /** 按层级查询全部（1 省 / 2 市 / 3 区县），前端用于编码→名称映射 */
    @RequirePerm(PERM_REGION_LIST)
    @GetMapping("/level/{level}")
    public MassageResult<List<RegionDTO>> listByLevel(@PathVariable("level") Integer level) {
        return opsFeignFacade.listRegionsByLevel(level);
    }
}
