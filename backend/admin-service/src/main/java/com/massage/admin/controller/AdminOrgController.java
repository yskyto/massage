package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.admin.service.AdminOrgService;
import com.massage.admin.service.vo.OrgNodeVO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 组织架构管理（组织结构树：总部/大区/城市/片区）
 */
@RestController
@RequestMapping("/admin/orgs")
@RequiredArgsConstructor
public class AdminOrgController {

    /** 菜单权限：进入组织架构模块即可查看 */
    private static final String PERM_ORG = "org";
    private static final String PERM_ORG_CREATE = "org:create";
    private static final String PERM_ORG_UPDATE = "org:update";
    private static final String PERM_ORG_DELETE = "org:delete";

    private final AdminOrgService adminOrgService;

    /** 组织树（全部） */
    @RequirePerm(PERM_ORG)
    @GetMapping("/tree")
    public MassageResult<List<OrgNodeVO>> tree() {
        return MassageResult.success(adminOrgService.tree());
    }

    /** 组织树（仅启用；账号绑组织下拉） */
    @RequirePerm(PERM_ORG)
    @GetMapping("/enabled")
    public MassageResult<List<OrgNodeVO>> treeEnabled() {
        return MassageResult.success(adminOrgService.treeEnabled());
    }

    /** 节点详情 */
    @RequirePerm(PERM_ORG)
    @GetMapping("/{id}")
    public MassageResult<OrgNodeVO> get(@PathVariable("id") Long id) {
        return MassageResult.success(adminOrgService.get(id));
    }

    /** 新增组织 */
    @RequirePerm(PERM_ORG_CREATE)
    @PostMapping
    public MassageResult<OrgNodeVO> create(@RequestBody OrgNodeVO req) {
        return MassageResult.success(adminOrgService.create(req));
    }

    /** 编辑组织 */
    @RequirePerm(PERM_ORG_UPDATE)
    @PutMapping("/{id}")
    public MassageResult<OrgNodeVO> update(@PathVariable("id") Long id, @RequestBody OrgNodeVO req) {
        return MassageResult.success(adminOrgService.update(id, req));
    }

    /** 启停组织 */
    @RequirePerm(PERM_ORG_UPDATE)
    @PutMapping("/{id}/status")
    public MassageResult<Void> updateStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        adminOrgService.updateStatus(id, status);
        return MassageResult.success(null);
    }

    /** 删除组织 */
    @RequirePerm(PERM_ORG_DELETE)
    @DeleteMapping("/{id}")
    public MassageResult<Void> delete(@PathVariable("id") Long id) {
        adminOrgService.delete(id);
        return MassageResult.success(null);
    }
}
