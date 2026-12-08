package com.massage.technician.service;

import com.massage.technician.api.vo.request.QualificationSaveReq;
import com.massage.technician.api.vo.request.ScheduleSaveReq;
import com.massage.technician.api.vo.request.TechnicianApplyReq;
import com.massage.technician.api.vo.request.TechnicianAuditReq;
import com.massage.technician.api.vo.request.TechnicianPageReq;
import com.massage.technician.api.vo.request.TechnicianProfileReq;
import com.massage.technician.api.vo.response.CreditLogDTO;
import com.massage.technician.api.vo.response.QualificationDTO;
import com.massage.technician.api.vo.response.ScheduleDTO;
import com.massage.technician.api.vo.response.TechnicianCreditDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.vo.response.TechnicianPageResult;

import java.util.List;

/**
 * 技师域服务：入驻、资质审核状态机、资料维护、在线状态、信用分
 */
public interface TechnicianService {

    /** 技师入驻申请（手机号唯一；status=0 待审核） */
    TechnicianDTO apply(TechnicianApplyReq req);

    /** 管理端直录技师（平台添加）：phone 管理端录入，创建即审核通过（status=1）、资质直接认可 */
    TechnicianDTO createByAdmin(TechnicianApplyReq req);

    /** 补交/重交资质材料（驳回后重交回到待审核） */
    List<QualificationDTO> addQualifications(Long id, List<QualificationSaveReq> qualifications);

    /** 查询资质材料列表 */
    List<QualificationDTO> getQualifications(Long id);

    /** 管理端审核：1 通过 / 4 驳回 */
    TechnicianDTO audit(Long id, TechnicianAuditReq req);

    /** 管理端分页查询 */
    TechnicianPageResult page(TechnicianPageReq req);

    /** 技师详情（含资质/相册/时段） */
    TechnicianDTO getById(Long id);

    /** 按手机号查技师（未入驻返回 null） */
    TechnicianDTO findByPhone(String phone);

    /** 已开通城市列表（正常接单技师的城市去重） */
    List<String> listCityCodes();

    /** 资料维护（简介/技能标签/相册/头像） */
    TechnicianDTO updateProfile(Long id, TechnicianProfileReq req);

    /** 设置可接时段（全量覆盖） */
    void updateSchedule(Long id, List<ScheduleSaveReq> schedule);

    /** 查询可接时段 */
    List<ScheduleDTO> getSchedule(Long id);

    /** 在线状态切换（需 status=1 正常接单） */
    void updateOnlineStatus(Long id, Integer status);

    /** 技师挂靠门店（转移归属；目标门店必须存在且启用） */
    void bindStore(Long id, Long storeId);

    /** 信用分详情 */
    TechnicianCreditDTO getCredit(Long id);

    /** 信用分变更（负数扣分，下限 0） */
    TechnicianCreditDTO changeCredit(Long id, CreditLogDTO log);

    /** 技师总数（BI 看板，F1） */
    Long countTechnicians();
}
