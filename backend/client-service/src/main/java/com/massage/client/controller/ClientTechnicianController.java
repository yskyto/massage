package com.massage.client.controller;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.request.QualificationSaveReq;
import com.massage.technician.api.vo.request.ScheduleSaveReq;
import com.massage.technician.api.vo.request.TechnicianApplyReq;
import com.massage.technician.api.vo.request.TechnicianLoginReq;
import com.massage.technician.api.vo.request.TechnicianProfileReq;
import com.massage.technician.api.vo.request.TechnicianStatusReq;
import com.massage.technician.api.vo.response.QualificationDTO;
import com.massage.technician.api.vo.response.ScheduleDTO;
import com.massage.technician.api.vo.response.TechnicianCreditDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.vo.response.TechnicianLoginDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 技师端聚合接口（client-service BFF）：登录 / 入驻 / 资料 / 资质 / 时段 / 在线状态 / 信用分。
 * 身份链路（G 阶段重构）：技师独立登录 → technician-service 签发技师 JWT（sub=technicianId），
 * 网关按技师前缀公钥验签，本控制器经 technician-service resolve 解析 technicianId 注入身份。
 * 与 C 端用户体系完全解耦：不再依赖 C 端登录态 token → userId → 手机号反查技师。
 * <ul>
 *   <li>公开接口（网关白名单）：sms-code 验证码下发 / login 登录 / apply 入驻申请（手机号+验证码，免登录）</li>
 *   <li>登录接口：me 及以下均需技师 JWT（网关验签 + 本控制器解析双重防线）</li>
 * </ul>
 */
@RestController
@RequestMapping("/client/technician")
@RequiredArgsConstructor
public class ClientTechnicianController {

    private final TechnicianFeignFacade technicianFeignFacade;

    // ==================== 公开：验证码 / 登录 / 入驻申请 ====================

    /** 下发登录验证码（技师域 mock；返回验证码便于开发联调） */
    @PostMapping("/sms-code")
    public MassageResult<String> sendSmsCode(@RequestParam("phone") String phone) {
        return technicianFeignFacade.sendSmsCode(phone);
    }

    /** 技师登录：验证码校验 → 审核通过校验 → 签发技师 JWT */
    @PostMapping("/login")
    public MassageResult<TechnicianLoginDTO> login(@RequestBody TechnicianLoginReq req) {
        return technicianFeignFacade.login(req);
    }

    /** 技师入驻申请（手机号 + 验证码，免登录；验证通过后由技师域创建待审核技师） */
    @PostMapping("/apply")
    public MassageResult<TechnicianDTO> apply(@RequestParam("smsCode") String smsCode,
                                              @RequestBody TechnicianApplyReq req) {
        if (req == null || !StringUtils.hasText(req.getPhone())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        MassageResult<Boolean> verify = technicianFeignFacade.verifySmsCode(req.getPhone(), smsCode);
        if (!verify.isSuccess() || !Boolean.TRUE.equals(verify.getData())) {
            throw new BusinessException(MassageResultCode.SMS_CODE_ERROR);
        }
        // 已入驻则拒绝重复申请
        MassageResult<TechnicianDTO> exists = technicianFeignFacade.findByPhone(req.getPhone());
        if (exists.isSuccess() && exists.getData() != null) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_PHONE_EXISTS);
        }
        return technicianFeignFacade.apply(req);
    }

    // ==================== 登录后：技师身份操作 ====================

    /** 当前技师信息（登录后必有技师档案） */
    @GetMapping("/me")
    public MassageResult<TechnicianDTO> me(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        return technicianFeignFacade.getById(requireTechnicianId(auth));
    }

    /** 资料维护（简介/技能标签/相册/头像） */
    @PutMapping("/profile")
    public MassageResult<TechnicianDTO> updateProfile(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @RequestBody TechnicianProfileReq req) {
        return technicianFeignFacade.updateProfile(requireTechnicianId(auth), req);
    }

    /** 资质材料列表 */
    @GetMapping("/qualifications")
    public MassageResult<List<QualificationDTO>> getQualifications(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        return technicianFeignFacade.getQualifications(requireTechnicianId(auth));
    }

    /** 补交/重交资质材料（驳回后重新提交） */
    @PostMapping("/qualifications")
    public MassageResult<List<QualificationDTO>> addQualifications(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @RequestBody List<QualificationSaveReq> qualifications) {
        return technicianFeignFacade.addQualifications(requireTechnicianId(auth), qualifications);
    }

    /** 可接时段 */
    @GetMapping("/schedule")
    public MassageResult<List<ScheduleDTO>> getSchedule(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        return technicianFeignFacade.getSchedule(requireTechnicianId(auth));
    }

    /** 设置可接时段（全量覆盖） */
    @PutMapping("/schedule")
    public MassageResult<Void> updateSchedule(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @RequestBody List<ScheduleSaveReq> schedule) {
        return technicianFeignFacade.updateSchedule(requireTechnicianId(auth), schedule);
    }

    /** 在线状态切换：0 离线 / 1 空闲 / 2 服务中 */
    @PutMapping("/online-status")
    public MassageResult<Void> updateOnlineStatus(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @RequestBody TechnicianStatusReq req) {
        return technicianFeignFacade.updateOnlineStatus(requireTechnicianId(auth), req);
    }

    /** 信用分详情 */
    @GetMapping("/credit")
    public MassageResult<TechnicianCreditDTO> getCredit(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        return technicianFeignFacade.getCredit(requireTechnicianId(auth));
    }

    // ==================== 私有辅助 ====================

    /** 技师 JWT → technicianId（technician-service 验签解析；网关已做第一层验签） */
    private Long requireTechnicianId(String auth) {
        MassageResult<Long> result = technicianFeignFacade.resolveTechnicianId(auth);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return result.getData();
    }
}
