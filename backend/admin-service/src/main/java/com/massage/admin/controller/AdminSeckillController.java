package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.SeckillItemDTO;
import com.massage.ops.api.dto.SeckillSaveReq;
import com.massage.ops.api.dto.StatusSaveReq;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端限时秒杀配置（数据在 ops-service 领域，本服务聚合 + 鉴权）。
 * 权限点：seckill:list 列表 / seckill:create 新增 / seckill:update 编辑 / seckill:delete 删除。
 */
@RestController
@RequestMapping("/admin/seckills")
@RequiredArgsConstructor
public class AdminSeckillController {

    private static final String PERM_SEC_KILL_LIST = "seckill:list";
    private static final String PERM_SEC_KILL_CREATE = "seckill:create";
    private static final String PERM_SEC_KILL_UPDATE = "seckill:update";
    private static final String PERM_SEC_KILL_DELETE = "seckill:delete";

    private final OpsFeignFacade opsFeignFacade;

    /** 秒杀配置全量列表（含下架，按 sort 升序） */
    @RequirePerm(PERM_SEC_KILL_LIST)
    @GetMapping
    public MassageResult<List<SeckillItemDTO>> listSeckills() {
        return opsFeignFacade.listSeckills();
    }

    /** 新增秒杀配置 */
    @RequirePerm(PERM_SEC_KILL_CREATE)
    @PostMapping
    public MassageResult<SeckillItemDTO> createSeckill(@RequestBody SeckillSaveReq req) {
        return opsFeignFacade.createSeckill(req);
    }

    /** 编辑秒杀配置 */
    @RequirePerm(PERM_SEC_KILL_UPDATE)
    @PutMapping("/{id}")
    public MassageResult<SeckillItemDTO> updateSeckill(@PathVariable("id") Long id, @RequestBody SeckillSaveReq req) {
        return opsFeignFacade.updateSeckill(id, req);
    }

    /** 删除秒杀配置（软删） */
    @RequirePerm(PERM_SEC_KILL_DELETE)
    @DeleteMapping("/{id}")
    public MassageResult<Void> deleteSeckill(@PathVariable("id") Long id) {
        return opsFeignFacade.deleteSeckill(id);
    }

    /** 秒杀上下架 */
    @RequirePerm(PERM_SEC_KILL_UPDATE)
    @PostMapping("/{id}/status")
    public MassageResult<SeckillItemDTO> updateSeckillStatus(@PathVariable("id") Long id, @RequestBody StatusSaveReq req) {
        return opsFeignFacade.updateSeckillStatus(id, req);
    }
}
