package com.massage.technician.api;

import com.massage.common.result.MassageResult;
import com.massage.technician.api.vo.request.QualificationSaveReq;
import com.massage.technician.api.vo.request.ScheduleSaveReq;
import com.massage.technician.api.vo.request.ServiceCategorySaveReq;
import com.massage.technician.api.vo.request.ServiceItemSaveReq;
import com.massage.technician.api.vo.request.StoreBindReq;
import com.massage.technician.api.vo.request.TechnicianApplyReq;
import com.massage.technician.api.vo.request.TechnicianAuditReq;
import com.massage.technician.api.vo.request.TechnicianLoginReq;
import com.massage.technician.api.vo.request.TechnicianPageReq;
import com.massage.technician.api.vo.request.TechnicianProfileReq;
import com.massage.technician.api.vo.request.TechnicianStatusReq;
import com.massage.technician.api.vo.response.CreditLogDTO;
import com.massage.technician.api.vo.response.QualificationDTO;
import com.massage.technician.api.vo.response.ScheduleDTO;
import com.massage.technician.api.vo.response.ServiceCategoryDTO;
import com.massage.technician.api.vo.response.ServiceItemDTO;
import com.massage.technician.api.vo.response.TechnicianCreditDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.vo.response.TechnicianLoginDTO;
import com.massage.technician.api.vo.response.TechnicianPageResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 技师服务 RPC 契约门面：服务间调用（Feign 代理）与实现方（TechnicianFacadeImpl）共用本接口。
 * 路径与签名唯一来源于本接口注解；实现方 implements 本接口即被 Spring MVC 注册同一映射，
 * 类上无需再写 @RequestMapping。内部路径不含 /api（网关 /api/{service}/** StripPrefix=2 剥两级）。
 * <p>领域边界：technician-service 承载技师域能力（入驻/资质审核/服务分类项目/资料/信用分）。
 * 面向聚合服务：client-service（技师端/C 端）与 admin-service（管理端审核与服务项目配置）经 Feign 调用。
 */
@FeignClient(name = "technician-service", contextId = "technicianServiceClient")
public interface TechnicianFeignFacade {

    // ==================== 入驻与审核 ====================

    /** 技师入驻申请（手机号唯一；创建 status=0 待审核，资质材料一并提交） */
    @PostMapping("/technician/apply")
    MassageResult<TechnicianDTO> apply(@RequestBody TechnicianApplyReq req);

    /** 管理端直录技师（平台添加：phone 由管理端录入；创建即审核通过 status=1，资质材料 status=1 直接认可） */
    @PostMapping("/technician/create")
    MassageResult<TechnicianDTO> createByAdmin(@RequestBody TechnicianApplyReq req);

    /** 补交/重交资质材料（驳回后重新提交走此接口，技师回到待审核） */
    @PostMapping("/technician/{id}/qualifications")
    MassageResult<List<QualificationDTO>> addQualifications(@PathVariable("id") Long id,
                                                            @RequestBody List<QualificationSaveReq> qualifications);

    /** 查询资质材料列表 */
    @GetMapping("/technician/{id}/qualifications")
    MassageResult<List<QualificationDTO>> getQualifications(@PathVariable("id") Long id);

    /** 管理端审核：status=1 通过 / 4 驳回（驳回需填 remark，技师可修改后重新提交） */
    @PostMapping("/technician/{id}/audit")
    MassageResult<TechnicianDTO> audit(@PathVariable("id") Long id, @RequestBody TechnicianAuditReq req);

    /** 管理端技师分页（状态/城市/关键词筛选） */
    @PostMapping("/technician/page")
    MassageResult<TechnicianPageResult> page(@RequestBody TechnicianPageReq req);

    /** 技师详情（含资质/相册/可接时段） */
    @GetMapping("/technician/{id}")
    MassageResult<TechnicianDTO> getById(@PathVariable("id") Long id);

    /** 按手机号查技师（登录态身份定位；未入驻返回 success(null)） */
    @GetMapping("/technician/phone/{phone}")
    MassageResult<TechnicianDTO> findByPhone(@PathVariable("phone") String phone);

    /** 已开通城市列表（C 端城市切换：正常接单技师的城市去重） */
    @GetMapping("/technician/cities")
    MassageResult<List<String>> listCityCodes();

    // ==================== 技师独立登录（G 阶段新增，与 C 端用户体系解耦） ====================

    /** 下发技师登录短信验证码（开发期 mock 直接返回验证码，生产替换短信网关） */
    @PostMapping("/technician/sms-code")
    MassageResult<String> sendSmsCode(@org.springframework.web.bind.annotation.RequestParam("phone") String phone);

    /** 校验验证码（入驻申请/登录前通用；校验通过即消费，防重放） */
    @PostMapping("/technician/sms/verify")
    MassageResult<Boolean> verifySmsCode(@org.springframework.web.bind.annotation.RequestParam("phone") String phone,
                                         @org.springframework.web.bind.annotation.RequestParam("smsCode") String smsCode);

    /** 技师登录：校验验证码 → 按手机号定位技师 → 校验审核通过(status=1) → 签发技师 JWT */
    @PostMapping("/technician/login")
    MassageResult<TechnicianLoginDTO> login(@RequestBody TechnicianLoginReq req);

    /** 解析技师 JWT（网关已验签，此处返回 sub=technicianId；BFF 供身份注入） */
    @GetMapping("/technician/token/technician-id")
    MassageResult<Long> resolveTechnicianId(@org.springframework.web.bind.annotation.RequestHeader("Authorization") String auth);

    // ==================== 服务分类 / 项目 ====================

    /** 服务分类列表（status 可选过滤） */
    @GetMapping("/service/categories")
    MassageResult<List<ServiceCategoryDTO>> listCategories(@RequestParam(value = "status", required = false) Integer status);

    /** 新增服务分类 */
    @PostMapping("/service/categories")
    MassageResult<ServiceCategoryDTO> createCategory(@RequestBody ServiceCategorySaveReq req);

    /** 更新服务分类 */
    @PutMapping("/service/categories/{id}")
    MassageResult<ServiceCategoryDTO> updateCategory(@PathVariable("id") Long id, @RequestBody ServiceCategorySaveReq req);

    /** 服务项目列表（可按分类/状态过滤） */
    @GetMapping("/service/items")
    MassageResult<List<ServiceItemDTO>> listItems(@RequestParam(value = "categoryId", required = false) Long categoryId,
                                                  @RequestParam(value = "status", required = false) Integer status);

    /** 按 ID 查询服务项目（下单/试算取价格时长快照） */
    @GetMapping("/service/items/{id}")
    MassageResult<ServiceItemDTO> getItemById(@PathVariable("id") Long id);

    /** 新增服务项目 */
    @PostMapping("/service/items")
    MassageResult<ServiceItemDTO> createItem(@RequestBody ServiceItemSaveReq req);

    /** 更新服务项目 */
    @PutMapping("/service/items/{id}")
    MassageResult<ServiceItemDTO> updateItem(@PathVariable("id") Long id, @RequestBody ServiceItemSaveReq req);

    /** 服务项目上下架 */
    @PostMapping("/service/items/{id}/status")
    MassageResult<Void> updateItemStatus(@PathVariable("id") Long id, @RequestBody TechnicianStatusReq req);

    // ==================== 技师资料 / 接单 ====================

    /** 资料维护：简介/技能标签/相册 */
    @PutMapping("/technician/{id}/profile")
    MassageResult<TechnicianDTO> updateProfile(@PathVariable("id") Long id, @RequestBody TechnicianProfileReq req);

    /** 设置可接时段（全量覆盖） */
    @PutMapping("/technician/{id}/schedule")
    MassageResult<Void> updateSchedule(@PathVariable("id") Long id, @RequestBody List<ScheduleSaveReq> schedule);

    /** 查询可接时段 */
    @GetMapping("/technician/{id}/schedule")
    MassageResult<List<ScheduleDTO>> getSchedule(@PathVariable("id") Long id);

    /** 在线状态切换：0 离线 / 1 空闲 / 2 服务中（需 status=1 正常接单） */
    @PutMapping("/technician/{id}/online-status")
    MassageResult<Void> updateOnlineStatus(@PathVariable("id") Long id, @RequestBody TechnicianStatusReq req);

    /** 技师挂靠门店（转移归属；目标门店必须存在且启用） */
    @PutMapping("/technician/{id}/store")
    MassageResult<Void> bindStore(@PathVariable("id") Long id, @RequestBody StoreBindReq req);

    // ==================== 信用分 ====================

    /** 信用分详情 + 扣分明细 */
    @GetMapping("/technician/{id}/credit")
    MassageResult<TechnicianCreditDTO> getCredit(@PathVariable("id") Long id);

    /** 信用分变更（内部使用：拒单/差评/投诉/爽约；负数扣分） */
    @PostMapping("/technician/{id}/credit")
    MassageResult<TechnicianCreditDTO> changeCredit(@PathVariable("id") Long id, @RequestBody CreditLogDTO log);

    /** 技师总数（BI 看板，F1） */
    @GetMapping("/technician/count")
    MassageResult<Long> countTechnicians();
}
