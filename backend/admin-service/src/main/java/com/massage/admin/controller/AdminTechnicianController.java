package com.massage.admin.controller;

import com.massage.admin.auth.AdminSessionContext;
import com.massage.admin.auth.RequirePerm;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.service.AdminOrgService;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.request.ScheduleSaveReq;
import com.massage.technician.api.vo.request.StoreBindReq;
import com.massage.technician.api.vo.request.TechnicianApplyReq;
import com.massage.technician.api.vo.request.TechnicianAuditReq;
import com.massage.technician.api.vo.request.TechnicianPageReq;
import com.massage.technician.api.vo.request.TechnicianProfileReq;
import com.massage.technician.api.vo.request.TechnicianStatusReq;
import com.massage.technician.api.vo.response.ScheduleDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.vo.response.TechnicianPageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;

/**
 * 管理端技师（技师数据在 technician-service 领域，本服务聚合 + 鉴权 + 数据权限）。
 * 权限点：technician:list 分页 / technician:detail 详情 / technician:audit 审核 / technician:create 添加 /
 * technician:schedule 排班 / technician:online 上下线 / technician:store 挂靠门店。
 * 数据权限：按角色 data_scope + 账号归属解析可见范围注入过滤；详情/写操作级校验归属。
 * - super_admin：全量；
 * - agent_admin（大区/城市管理员）：可见组织树城市集合；
 * - store_admin（门店管理员）：仅绑定门店内技师。
 */
@RestController
@RequestMapping("/admin/technicians")
@RequiredArgsConstructor
public class AdminTechnicianController {

    private static final String PERM_TECH_LIST = "technician:list";
    private static final String PERM_TECH_DETAIL = "technician:detail";
    private static final String PERM_TECH_AUDIT = "technician:audit";
    private static final String PERM_TECH_CREATE = "technician:create";
    private static final String PERM_TECH_SCHEDULE = "technician:schedule";
    private static final String PERM_TECH_ONLINE = "technician:online";
    private static final String PERM_TECH_STORE = "technician:store";
    private static final String PERM_TECH_PROFILE = "technician:profile";

    private static final String ROLE_CODE_STORE_ADMIN = "store_admin";

    private final AdminOrgService adminOrgService;
    private final TechnicianFeignFacade technicianFeignFacade;

    /** 技师分页（数据范围随会话归属解析：城市管理员按可见城市，门店管理员按绑定门店） */
    @RequirePerm(PERM_TECH_LIST)
    @GetMapping
    public MassageResult<TechnicianPageResult> pageTechnicians(
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "cityCode", required = false) String cityCode,
            @RequestParam(value = "keyword", required = false) String keyword) {
        AdminSessionDTO session = AdminSessionContext.get();
        TechnicianPageReq req = new TechnicianPageReq();
        req.setPage(page);
        req.setSize(size);
        req.setStatus(status);
        req.setCityCode(cityCode);
        req.setKeyword(keyword);
        if (isStoreAdmin(session)) {
            req.setStoreIds(session.getStoreId() == null ? Collections.emptyList() : List.of(session.getStoreId()));
        } else {
            List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
            req.setCityCodes(visibleCities);
        }
        return technicianFeignFacade.page(req);
    }

    /** 技师详情（数据范围校验：城市管理员城市命中 / 门店管理员门店命中） */
    @RequirePerm(PERM_TECH_DETAIL)
    @GetMapping("/{id}")
    public MassageResult<TechnicianDTO> getTechnicianDetail(@PathVariable("id") Long id) {
        AdminSessionDTO session = AdminSessionContext.get();
        TechnicianDTO technician = fetchTechnician(id);
        checkAccess(session, technician);
        return MassageResult.success(technician);
    }

    /** 技师审核（status=1 通过 / 4 驳回，驳回必填 remark；写操作归属校验） */
    @RequirePerm(PERM_TECH_AUDIT)
    @PostMapping("/{id}/audit")
    public MassageResult<TechnicianDTO> auditTechnician(
            @PathVariable("id") Long id,
            @RequestBody TechnicianAuditReq req) {
        if (req == null || req.getStatus() == null || (req.getStatus() != 1 && req.getStatus() != 4)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (req.getStatus() == 4 && (req.getRemark() == null || req.getRemark().isBlank())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "驳回必须填写原因");
        }
        AdminSessionDTO session = AdminSessionContext.get();
        checkAccess(session, fetchTechnician(id));
        return technicianFeignFacade.audit(id, req);
    }

    /** 添加技师（管理端直录，创建即审核通过可上线；城市必须命中数据权限） */
    @RequirePerm(PERM_TECH_CREATE)
    @PostMapping
    public MassageResult<TechnicianDTO> createTechnician(@RequestBody TechnicianApplyReq req) {
        if (req == null || !StringUtils.hasText(req.getPhone()) || !StringUtils.hasText(req.getCityCode())
                || !StringUtils.hasText(req.getRealName())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "手机号、真实姓名、城市编码必填");
        }
        if (!req.getPhone().matches("^1\\d{10}$")) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "手机号格式不正确");
        }
        AdminSessionDTO session = AdminSessionContext.get();
        if (isStoreAdmin(session)) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "门店管理员无权添加技师");
        }
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        if (visibleCities != null && !visibleCities.contains(req.getCityCode())) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权在该城市添加技师");
        }
        return technicianFeignFacade.createByAdmin(req);
    }

    /** 技师排班（读）：门店管理员仅可读自己门店技师 */
    @RequirePerm(PERM_TECH_SCHEDULE)
    @GetMapping("/{id}/schedule")
    public MassageResult<List<ScheduleDTO>> getSchedule(@PathVariable("id") Long id) {
        AdminSessionDTO session = AdminSessionContext.get();
        checkAccess(session, fetchTechnician(id));
        return technicianFeignFacade.getSchedule(id);
    }

    /** 技师排班（写）：覆盖式更新一周可接时段 */
    @RequirePerm(PERM_TECH_SCHEDULE)
    @PutMapping("/{id}/schedule")
    public MassageResult<Void> updateSchedule(@PathVariable("id") Long id,
                                              @RequestBody List<ScheduleSaveReq> schedule) {
        AdminSessionDTO session = AdminSessionContext.get();
        checkAccess(session, fetchTechnician(id));
        return technicianFeignFacade.updateSchedule(id, schedule);
    }

    /** 技师上下线（门店管理员统一排班/上下线入口） */
    @RequirePerm(PERM_TECH_ONLINE)
    @PostMapping("/{id}/online-status")
    public MassageResult<Void> updateOnlineStatus(@PathVariable("id") Long id,
                                                  @RequestBody TechnicianStatusReq req) {
        if (req == null || req.getStatus() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        AdminSessionDTO session = AdminSessionContext.get();
        checkAccess(session, fetchTechnician(id));
        return technicianFeignFacade.updateOnlineStatus(id, req);
    }

    /** 技师挂靠门店（转移归属；平台/城市运营操作，门店管理员无权） */
    @RequirePerm(PERM_TECH_STORE)
    @PutMapping("/{id}/store")
    public MassageResult<Void> bindStore(@PathVariable("id") Long id, @RequestBody StoreBindReq req) {
        if (req == null || req.getStoreId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "目标门店必填");
        }
        AdminSessionDTO session = AdminSessionContext.get();
        if (isStoreAdmin(session)) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "门店管理员无权转移技师归属");
        }
        checkAccess(session, fetchTechnician(id));
        return technicianFeignFacade.bindStore(id, req);
    }

    /** 技师资料编辑（个人照片主图/相册/简介/技能标签，全量覆盖；写操作归属校验） */
    @RequirePerm(PERM_TECH_PROFILE)
    @PutMapping("/{id}/profile")
    public MassageResult<TechnicianDTO> updateProfile(@PathVariable("id") Long id,
                                                      @RequestBody TechnicianProfileReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        AdminSessionDTO session = AdminSessionContext.get();
        checkAccess(session, fetchTechnician(id));
        return technicianFeignFacade.updateProfile(id, req);
    }

    // ==================== 数据权限辅助 ====================

    private boolean isStoreAdmin(AdminSessionDTO session) {
        return session != null && ROLE_CODE_STORE_ADMIN.equals(session.getRoleCode());
    }

    /** 取技师实体（不存在抛 400；Feign 业务异常已由 ErrorDecoder 还原） */
    private TechnicianDTO fetchTechnician(Long id) {
        MassageResult<TechnicianDTO> result = technicianFeignFacade.getById(id);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), "技师不存在");
        }
        return result.getData();
    }

    /** 数据权限归属校验：门店管理员按 storeId、其余按可见城市集合 */
    private void checkAccess(AdminSessionDTO session, TechnicianDTO technician) {
        if (session == null || technician == null) {
            throw new BusinessException(MassageResultCode.FORBIDDEN);
        }
        if (isStoreAdmin(session)) {
            if (session.getStoreId() == null
                    || technician.getStoreId() == null
                    || !session.getStoreId().equals(technician.getStoreId())) {
                throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权访问其他门店的技师");
            }
            return;
        }
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        if (visibleCities != null && (technician.getCityCode() == null || !visibleCities.contains(technician.getCityCode()))) {
            throw new BusinessException(MassageResultCode.FORBIDDEN);
        }
    }
}
