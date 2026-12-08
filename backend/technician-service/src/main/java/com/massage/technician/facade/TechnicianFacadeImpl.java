package com.massage.technician.facade;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.TechnicianFeignFacade;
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
import com.massage.technician.auth.SmsCodeService;
import com.massage.technician.auth.TechnicianTokenService;
import com.massage.technician.service.ServiceCatalogService;
import com.massage.technician.service.TechnicianService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 技师服务内部 RPC 门面：implements TechnicianFeignFacade，路径/签名契约由接口单源定义，
 * Spring MVC 从接口继承映射（类上无需 @RequestMapping，方法上无需重复注解）。
 */
@RestController
@RequiredArgsConstructor
public class TechnicianFacadeImpl implements TechnicianFeignFacade {

    private final TechnicianService technicianService;
    private final ServiceCatalogService serviceCatalogService;
    private final SmsCodeService smsCodeService;
    private final TechnicianTokenService technicianTokenService;

    @Override
    public MassageResult<TechnicianDTO> apply(TechnicianApplyReq req) {
        return MassageResult.success(technicianService.apply(req));
    }

    @Override
    public MassageResult<TechnicianDTO> createByAdmin(TechnicianApplyReq req) {
        return MassageResult.success(technicianService.createByAdmin(req));
    }

    @Override
    public MassageResult<List<QualificationDTO>> addQualifications(Long id, List<QualificationSaveReq> qualifications) {
        return MassageResult.success(technicianService.addQualifications(id, qualifications));
    }

    @Override
    public MassageResult<List<QualificationDTO>> getQualifications(Long id) {
        return MassageResult.success(technicianService.getQualifications(id));
    }

    @Override
    public MassageResult<TechnicianDTO> audit(Long id, TechnicianAuditReq req) {
        return MassageResult.success(technicianService.audit(id, req));
    }

    @Override
    public MassageResult<TechnicianPageResult> page(TechnicianPageReq req) {
        return MassageResult.success(technicianService.page(req));
    }

    @Override
    public MassageResult<TechnicianDTO> getById(Long id) {
        return MassageResult.success(technicianService.getById(id));
    }

    @Override
    public MassageResult<TechnicianDTO> findByPhone(String phone) {
        return MassageResult.success(technicianService.findByPhone(phone));
    }

    @Override
    public MassageResult<List<String>> listCityCodes() {
        return MassageResult.success(technicianService.listCityCodes());
    }

    @Override
    public MassageResult<List<ServiceCategoryDTO>> listCategories(Integer status) {
        return MassageResult.success(serviceCatalogService.listCategories(status));
    }

    @Override
    public MassageResult<ServiceCategoryDTO> createCategory(ServiceCategorySaveReq req) {
        return MassageResult.success(serviceCatalogService.createCategory(req));
    }

    @Override
    public MassageResult<ServiceCategoryDTO> updateCategory(Long id, ServiceCategorySaveReq req) {
        return MassageResult.success(serviceCatalogService.updateCategory(id, req));
    }

    @Override
    public MassageResult<List<ServiceItemDTO>> listItems(Long categoryId, Integer status) {
        return MassageResult.success(serviceCatalogService.listItems(categoryId, status));
    }

    @Override
    public MassageResult<ServiceItemDTO> getItemById(Long id) {
        return MassageResult.success(serviceCatalogService.getItemById(id));
    }

    @Override
    public MassageResult<ServiceItemDTO> createItem(ServiceItemSaveReq req) {
        return MassageResult.success(serviceCatalogService.createItem(req));
    }

    @Override
    public MassageResult<ServiceItemDTO> updateItem(Long id, ServiceItemSaveReq req) {
        return MassageResult.success(serviceCatalogService.updateItem(id, req));
    }

    @Override
    public MassageResult<Void> updateItemStatus(Long id, TechnicianStatusReq req) {
        serviceCatalogService.updateItemStatus(id, req == null ? null : req.getStatus());
        return MassageResult.success();
    }

    @Override
    public MassageResult<TechnicianDTO> updateProfile(Long id, TechnicianProfileReq req) {
        return MassageResult.success(technicianService.updateProfile(id, req));
    }

    @Override
    public MassageResult<Void> updateSchedule(Long id, List<ScheduleSaveReq> schedule) {
        technicianService.updateSchedule(id, schedule);
        return MassageResult.success();
    }

    @Override
    public MassageResult<List<ScheduleDTO>> getSchedule(Long id) {
        return MassageResult.success(technicianService.getSchedule(id));
    }

    @Override
    public MassageResult<Void> updateOnlineStatus(Long id, TechnicianStatusReq req) {
        technicianService.updateOnlineStatus(id, req == null ? null : req.getStatus());
        return MassageResult.success();
    }

    @Override
    public MassageResult<Void> bindStore(Long id, StoreBindReq req) {
        technicianService.bindStore(id, req == null ? null : req.getStoreId());
        return MassageResult.success();
    }

    @Override
    public MassageResult<TechnicianCreditDTO> getCredit(Long id) {
        return MassageResult.success(technicianService.getCredit(id));
    }

    @Override
    public MassageResult<TechnicianCreditDTO> changeCredit(Long id, CreditLogDTO log) {
        return MassageResult.success(technicianService.changeCredit(id, log));
    }

    @Override
    public MassageResult<Long> countTechnicians() {
        return MassageResult.success(technicianService.countTechnicians());
    }

    // ==================== 技师独立登录（G 阶段新增） ====================

    @Override
    public MassageResult<String> sendSmsCode(String phone) {
        if (!StringUtils.hasText(phone)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(smsCodeService.send(phone));
    }

    @Override
    public MassageResult<Boolean> verifySmsCode(String phone, String smsCode) {
        return MassageResult.success(smsCodeService.verify(phone, smsCode));
    }

    @Override
    public MassageResult<TechnicianLoginDTO> login(TechnicianLoginReq req) {
        if (req == null || !StringUtils.hasText(req.getPhone()) || !StringUtils.hasText(req.getSmsCode())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (!smsCodeService.verify(req.getPhone(), req.getSmsCode())) {
            throw new BusinessException(MassageResultCode.SMS_CODE_ERROR);
        }
        TechnicianDTO technician = technicianService.findByPhone(req.getPhone());
        if (technician == null) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_NOT_FOUND);
        }
        // 已入驻即可登录（status 0 待审核 / 1 通过 / 4 驳回）：驳回技师需登录补交资质；
        // 接单能力由前端按 status 控制，后端 updateOnlineStatus 已校验 status=1。
        TechnicianLoginDTO dto = new TechnicianLoginDTO();
        dto.setToken(technicianTokenService.create(technician.getId()));
        dto.setTechnician(technician);
        return MassageResult.success(dto);
    }

    @Override
    public MassageResult<Long> resolveTechnicianId(String auth) {
        if (!StringUtils.hasText(auth) || !auth.startsWith("Bearer ")) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        Long technicianId = technicianTokenService.resolve(auth.substring(7));
        if (technicianId == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return MassageResult.success(technicianId);
    }
}
