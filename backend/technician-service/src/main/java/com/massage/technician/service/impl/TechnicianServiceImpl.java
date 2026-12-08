package com.massage.technician.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.vo.request.QualificationSaveReq;
import com.massage.technician.api.vo.request.ScheduleSaveReq;
import com.massage.technician.api.vo.request.TechnicianApplyReq;
import com.massage.technician.api.vo.request.TechnicianAuditReq;
import com.massage.technician.api.vo.request.TechnicianPageReq;
import com.massage.technician.api.vo.request.TechnicianProfileReq;
import com.massage.technician.api.vo.response.CreditLogDTO;
import com.massage.technician.api.vo.response.QualificationDTO;
import com.massage.technician.api.vo.response.ScheduleDTO;
import com.massage.technician.api.vo.response.ServiceItemDTO;
import com.massage.technician.api.vo.response.TechnicianCreditDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.vo.response.TechnicianPageResult;
import com.massage.technician.entity.ServiceCategory;
import com.massage.technician.entity.ServiceItem;
import com.massage.technician.entity.Store;
import com.massage.technician.entity.Technician;
import com.massage.technician.entity.TechnicianAlbum;
import com.massage.technician.entity.TechnicianCreditLog;
import com.massage.technician.entity.TechnicianQualification;
import com.massage.technician.entity.TechnicianSchedule;
import com.massage.technician.mapper.ServiceCategoryMapper;
import com.massage.technician.mapper.ServiceItemMapper;
import com.massage.technician.mapper.StoreMapper;
import com.massage.technician.mapper.TechnicianAlbumMapper;
import com.massage.technician.mapper.TechnicianCreditLogMapper;
import com.massage.technician.mapper.TechnicianMapper;
import com.massage.technician.mapper.TechnicianQualificationMapper;
import com.massage.technician.mapper.TechnicianScheduleMapper;
import com.massage.technician.service.TechnicianService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 技师域服务实现：入驻/审核状态机/资料/在线状态/信用分
 * <p>审核状态机：0待审核 → 1通过（上线接单）；0 → 4驳回待修改 → （重交材料）→ 0待审核 → ...
 * 3 封禁为平台处罚终态（阶段 C 订单风控使用）。
 */
@Service
@RequiredArgsConstructor
public class TechnicianServiceImpl implements TechnicianService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_CREDIT_SCORE = 100;
    private static final BigDecimal DEFAULT_AVG_SCORE = new BigDecimal("5.0");
    private static final BigDecimal DEFAULT_COMMISSION_RATIO = new BigDecimal("70.00");

    /** 审核状态：0 待审核 / 1 已审核（有接单资格，与在线开关独立） / 3 封禁 / 4 驳回待修改 */
    private static final int STATUS_PENDING = 0;
    private static final int STATUS_NORMAL = 1;
    private static final int STATUS_BANNED = 3;
    private static final int STATUS_REJECTED = 4;

    /** 资质材料状态 */
    private static final int QUAL_PENDING = 0;
    private static final int QUAL_PASSED = 1;
    private static final int QUAL_REJECTED = 2;

    /** 技能标签 → 服务分类（技师详情页按分类下发服务项目，不做模糊匹配） */
    private static final Map<String, Long> TAG_CATEGORY_MAP = Map.ofEntries(
            Map.entry("中式推拿", 1L),
            Map.entry("泰式SPA", 2L),
            Map.entry("精油SPA", 3L),
            Map.entry("理疗", 4L),
            Map.entry("艾灸养生", 5L),
            Map.entry("足疗", 6L),
            Map.entry("非遗采耳", 7L),
            Map.entry("纤体塑形", 8L),
            Map.entry("肩颈理疗", 4L),
            Map.entry("经络疏通", 4L),
            Map.entry("通络理疗", 4L),
            Map.entry("古法拉伸", 2L)
    );

    private final TechnicianMapper technicianMapper;
    private final TechnicianQualificationMapper qualificationMapper;
    private final TechnicianAlbumMapper albumMapper;
    private final TechnicianScheduleMapper scheduleMapper;
    private final TechnicianCreditLogMapper creditLogMapper;
    private final StoreMapper storeMapper;
    private final ServiceItemMapper itemMapper;
    private final ServiceCategoryMapper categoryMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TechnicianDTO apply(TechnicianApplyReq req) {
        validateApplyReq(req);

        Technician technician = buildTechnician(req);
        technician.setStatus(STATUS_PENDING);
        technicianMapper.insert(technician);

        if (req.getQualifications() != null && !req.getQualifications().isEmpty()) {
            insertQualifications(technician.getId(), req.getQualifications(), QUAL_PENDING);
        }
        return toDetailDto(technician.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TechnicianDTO createByAdmin(TechnicianApplyReq req) {
        validateApplyReq(req);

        Technician technician = buildTechnician(req);
        // 管理端直录：创建即审核通过（可上线接单）
        technician.setStatus(STATUS_NORMAL);
        technicianMapper.insert(technician);

        if (req.getQualifications() != null && !req.getQualifications().isEmpty()) {
            // 平台录入的资质直接认可（无需再走审核）
            insertQualifications(technician.getId(), req.getQualifications(), QUAL_PASSED);
        }
        return toDetailDto(technician.getId());
    }

    /** 入驻/直录公共校验：请求体、手机号格式与唯一性、城市 */
    private void validateApplyReq(TechnicianApplyReq req) {
        if (req == null || !StringUtils.hasText(req.getPhone()) || !StringUtils.hasText(req.getCityCode())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (!req.getPhone().matches("^1\\d{10}$")) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "手机号格式不正确");
        }
        Long exists = technicianMapper.selectCount(
                new LambdaQueryWrapper<Technician>().eq(Technician::getPhone, req.getPhone()));
        if (exists != null && exists > 0) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_PHONE_EXISTS);
        }
    }

    /** 构造技师基础实体（入驻与直录共用） */
    private Technician buildTechnician(TechnicianApplyReq req) {
        Technician technician = new Technician();
        technician.setPhone(req.getPhone());
        technician.setNickname(StringUtils.hasText(req.getNickname()) ? req.getNickname() : "技师" + req.getPhone().substring(7));
        technician.setRealName(req.getRealName());
        technician.setIdCardHash(StringUtils.hasText(req.getIdCard()) ? sha256Hex(req.getIdCard()) : null);
        technician.setHealthCertUrl(req.getHealthCertUrl());
        technician.setSkillTags(joinTags(req.getSkillTags()));
        technician.setIntroduce(req.getIntroduce());
        technician.setCityCode(req.getCityCode());
        technician.setAvatar(req.getAvatar());
        technician.setStoreId(req.getStoreId()); // null = 个人入驻技师（不挂靠门店）
        technician.setCreditScore(DEFAULT_CREDIT_SCORE);
        technician.setAvgScore(DEFAULT_AVG_SCORE);
        technician.setRejectOrderCnt(0);
        technician.setCommissionRatio(DEFAULT_COMMISSION_RATIO);
        technician.setOnlineStatus(0);
        return technician;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<QualificationDTO> addQualifications(Long id, List<QualificationSaveReq> qualifications) {
        Technician technician = getEntity(id);
        // 待审核或驳回状态才允许补交材料
        if (technician.getStatus() != STATUS_PENDING && technician.getStatus() != STATUS_REJECTED) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_AUDIT_STATUS_ERROR);
        }
        insertQualifications(id, qualifications);
        // 驳回后重交：回到待审核
        if (technician.getStatus() == STATUS_REJECTED) {
            technician.setStatus(STATUS_PENDING);
            technicianMapper.updateById(technician);
        }
        return getQualifications(id);
    }

    @Override
    public List<QualificationDTO> getQualifications(Long id) {
        getEntity(id);
        return qualificationMapper.selectList(
                        new LambdaQueryWrapper<TechnicianQualification>()
                                .eq(TechnicianQualification::getTechnicianId, id)
                                .orderByAsc(TechnicianQualification::getId))
                .stream().map(this::toQualDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TechnicianDTO audit(Long id, TechnicianAuditReq req) {
        Technician technician = getEntity(id);
        if (req == null || (req.getStatus() == null || (req.getStatus() != STATUS_NORMAL && req.getStatus() != STATUS_REJECTED))) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "审核结论仅支持：1 通过 / 4 驳回");
        }
        if (technician.getStatus() != STATUS_PENDING) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_AUDIT_STATUS_ERROR);
        }
        List<TechnicianQualification> qualifications = qualificationMapper.selectList(
                new LambdaQueryWrapper<TechnicianQualification>()
                        .eq(TechnicianQualification::getTechnicianId, id)
                        .eq(TechnicianQualification::getStatus, QUAL_PENDING));

        if (req.getStatus() == STATUS_NORMAL) {
            // 通过：技师上线，资质材料全部置为通过
            technician.setStatus(STATUS_NORMAL);
            qualifications.forEach(q -> {
                q.setStatus(QUAL_PASSED);
                qualificationMapper.updateById(q);
            });
        } else {
            // 驳回：技师进入驳回待修改，待审材料置驳回并记录原因
            if (!StringUtils.hasText(req.getRemark())) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "驳回必须填写原因");
            }
            technician.setStatus(STATUS_REJECTED);
            qualifications.forEach(q -> {
                q.setStatus(QUAL_REJECTED);
                q.setRemark(req.getRemark());
                qualificationMapper.updateById(q);
            });
        }
        technicianMapper.updateById(technician);
        return toDetailDto(id);
    }

    @Override
    public TechnicianPageResult page(TechnicianPageReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        int page = req.getPage() == null || req.getPage() < 1 ? 1 : req.getPage();
        int size = req.getSize() == null || req.getSize() < 1 ? 20 : Math.min(req.getSize(), MAX_PAGE_SIZE);

        LambdaQueryWrapper<Technician> wrapper = new LambdaQueryWrapper<>();
        if (req.getStatus() != null) {
            wrapper.eq(Technician::getStatus, req.getStatus());
        }
        // 在线状态过滤：C 端浏览传 onlineStatus=1 只展示可接单技师；管理端不传则不过滤
        if (req.getOnlineStatus() != null) {
            wrapper.eq(Technician::getOnlineStatus, req.getOnlineStatus());
        }
        if (StringUtils.hasText(req.getCityCode())) {
            wrapper.eq(Technician::getCityCode, req.getCityCode());
        }
        // 数据权限：可见城市集合非空时按 IN 过滤
        if (req.getCityCodes() != null && !req.getCityCodes().isEmpty()) {
            wrapper.in(Technician::getCityCode, req.getCityCodes());
        }
        // 数据权限：可见门店集合非空时按 store_id IN 过滤（门店管理员）
        if (req.getStoreIds() != null && !req.getStoreIds().isEmpty()) {
            wrapper.in(Technician::getStoreId, req.getStoreIds());
        }
        if (StringUtils.hasText(req.getKeyword())) {
            wrapper.and(w -> w.like(Technician::getNickname, req.getKeyword())
                    .or().like(Technician::getPhone, req.getKeyword())
                    .or().like(Technician::getRealName, req.getKeyword()));
        }
        // C 端技能标签筛选：擅长项目字段为逗号分隔，like 匹配
        if (StringUtils.hasText(req.getSkillTag())) {
            wrapper.like(Technician::getSkillTags, req.getSkillTag());
        }
        applySort(req.getSort(), wrapper);

        Page<Technician> result = technicianMapper.selectPage(Page.of(page, size), wrapper);
        TechnicianPageResult pageResult = new TechnicianPageResult();
        pageResult.setTotal(result.getTotal());
        pageResult.setRecords(result.getRecords().stream().map(this::toListDto).collect(Collectors.toList()));
        return pageResult;
    }

    @Override
    public TechnicianDTO getById(Long id) {
        return toDetailDto(id);
    }

    /** 分页排序：default id 倒序；rating 评分优先；recommend 空闲在前 + 评分优先（SQL 片段为固定常量，无注入风险） */
    private void applySort(String sort, LambdaQueryWrapper<Technician> wrapper) {
        if ("rating".equals(sort)) {
            wrapper.orderByDesc(Technician::getAvgScore).orderByDesc(Technician::getId);
        } else if ("recommend".equals(sort)) {
            wrapper.last(" ORDER BY (online_status = 1) DESC, avg_score DESC, id DESC ");
        } else {
            wrapper.orderByDesc(Technician::getId);
        }
    }

    @Override
    public TechnicianDTO findByPhone(String phone) {
        if (!StringUtils.hasText(phone)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Technician technician = technicianMapper.selectOne(
                new LambdaQueryWrapper<Technician>().eq(Technician::getPhone, phone));
        return technician == null ? null : toDetailDto(technician.getId());
    }

    @Override
    public List<String> listCityCodes() {
        return technicianMapper.selectObjs(
                        new LambdaQueryWrapper<Technician>()
                                .select(Technician::getCityCode)
                                .eq(Technician::getStatus, 1)
                                .eq(Technician::getIsDeleted, 0))
                .stream()
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TechnicianDTO updateProfile(Long id, TechnicianProfileReq req) {
        Technician technician = getEntity(id);
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (req.getIntroduce() != null) {
            technician.setIntroduce(req.getIntroduce());
        }
        if (req.getSkillTags() != null) {
            technician.setSkillTags(joinTags(req.getSkillTags()));
        }
        if (req.getAvatar() != null) {
            technician.setAvatar(req.getAvatar());
        }
        if (req.getDetailRich() != null) {
            technician.setDetailRich(req.getDetailRich());
        }
        if (req.getProvince() != null) {
            technician.setProvince(req.getProvince());
        }
        if (req.getEthnicity() != null) {
            technician.setEthnicity(req.getEthnicity());
        }
        if (req.getEducation() != null) {
            technician.setEducation(req.getEducation());
        }
        if (req.getHeightCm() != null) {
            technician.setHeightCm(req.getHeightCm());
        }
        if (req.getWeightKg() != null) {
            technician.setWeightKg(req.getWeightKg());
        }
        if (req.getCommissionRatio() != null) {
            if (req.getCommissionRatio().compareTo(BigDecimal.ZERO) < 0
                    || req.getCommissionRatio().compareTo(new BigDecimal("100")) > 0) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "佣金比例须在 0-100 之间");
            }
            technician.setCommissionRatio(req.getCommissionRatio());
        }
        technicianMapper.updateById(technician);

        // 相册全量覆盖
        if (req.getAlbum() != null) {
            albumMapper.update(null, new LambdaUpdateWrapper<TechnicianAlbum>()
                    .eq(TechnicianAlbum::getTechnicianId, id)
                    .set(TechnicianAlbum::getIsDeleted, 1));
            if (!req.getAlbum().isEmpty()) {
                List<TechnicianAlbum> albums = new ArrayList<>();
                for (int i = 0; i < req.getAlbum().size(); i++) {
                    TechnicianAlbum album = new TechnicianAlbum();
                    album.setTechnicianId(id);
                    album.setImgUrl(req.getAlbum().get(i));
                    album.setSort(i);
                    albums.add(album);
                }
                albums.forEach(albumMapper::insert);
            }
        }
        return toDetailDto(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSchedule(Long id, List<ScheduleSaveReq> schedule) {
        getEntity(id);
        if (schedule == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        for (ScheduleSaveReq s : schedule) {
            if (!StringUtils.hasText(s.getDate())
                    || !s.getDate().matches("^\\d{4}-\\d{2}-\\d{2}$")
                    || !StringUtils.hasText(s.getStartTime()) || !StringUtils.hasText(s.getEndTime())
                    || !s.getStartTime().matches("^([01]\\d|2[0-3]):[0-5]\\d$")
                    || !s.getEndTime().matches("^([01]\\d|2[0-3]):[0-5]\\d$")
                    || s.getStartTime().compareTo(s.getEndTime()) >= 0) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "时段格式不合法：date YYYY-MM-DD，时间 HH:mm 且 start < end");
            }
        }
        // 全量覆盖（逻辑删除旧时段）
        scheduleMapper.update(null, new LambdaUpdateWrapper<TechnicianSchedule>()
                .eq(TechnicianSchedule::getTechnicianId, id)
                .set(TechnicianSchedule::getIsDeleted, 1));
        for (ScheduleSaveReq s : schedule) {
            TechnicianSchedule entity = new TechnicianSchedule();
            entity.setTechnicianId(id);
            LocalDate date = LocalDate.parse(s.getDate());
            entity.setScheduleDate(date);
            // weekday 为兼容冗余列（NOT NULL 无默认值），按 0=周日..6=周六 反算填充
            entity.setWeekday(date.getDayOfWeek().getValue() % 7);
            entity.setStartTime(s.getStartTime());
            entity.setEndTime(s.getEndTime());
            scheduleMapper.insert(entity);
        }
    }

    @Override
    public List<ScheduleDTO> getSchedule(Long id) {
        getEntity(id);
        LocalDate from = LocalDate.now();
        return scheduleMapper.selectList(
                        new LambdaQueryWrapper<TechnicianSchedule>()
                                .eq(TechnicianSchedule::getTechnicianId, id)
                                .ge(TechnicianSchedule::getScheduleDate, from)
                                .orderByAsc(TechnicianSchedule::getScheduleDate, TechnicianSchedule::getStartTime))
                .stream().map(this::toScheduleDto).collect(Collectors.toList());
    }

    @Override
    public void updateOnlineStatus(Long id, Integer status) {
        Technician technician = getEntity(id);
        if (status == null || status < 0 || status > 2) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "在线状态仅支持：0 离线 / 1 空闲 / 2 服务中");
        }
        if (technician.getStatus() != STATUS_NORMAL) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_NOT_AUDITED);
        }
        technician.setOnlineStatus(status);
        technicianMapper.updateById(technician);
    }

    @Override
    public void bindStore(Long id, Long storeId) {
        if (storeId == null || storeId <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "目标门店必填");
        }
        Technician technician = getEntity(id);
        Store store = storeMapper.selectById(storeId);
        if (store == null || store.getIsDeleted() != null && store.getIsDeleted() == 1
                || store.getStoreType() != null && store.getStoreType() == 1) {
            // store_type=1 为历史种子记录（原"平台总店"），不可作为挂靠目标
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "目标门店不存在");
        }
        if (store.getStatus() == null || store.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "目标门店已停用，不能挂靠");
        }
        technician.setStoreId(storeId);
        technicianMapper.updateById(technician);
    }

    @Override
    public TechnicianCreditDTO getCredit(Long id) {
        getEntity(id);
        TechnicianCreditDTO dto = new TechnicianCreditDTO();
        List<TechnicianCreditLog> logs = creditLogMapper.selectList(
                new LambdaQueryWrapper<TechnicianCreditLog>()
                        .eq(TechnicianCreditLog::getTechnicianId, id)
                        .orderByDesc(TechnicianCreditLog::getId));
        dto.setCreditScore(getEntity(id).getCreditScore());
        dto.setLogs(logs.stream().map(this::toCreditLogDto).collect(Collectors.toList()));
        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TechnicianCreditDTO changeCredit(Long id, CreditLogDTO log) {
        Technician technician = getEntity(id);
        if (log == null || log.getChangeScore() == null || log.getChangeScore() == 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "信用分变动不能为 0");
        }
        int newScore = Math.max(0, technician.getCreditScore() + log.getChangeScore());
        technician.setCreditScore(newScore);
        technicianMapper.updateById(technician);

        TechnicianCreditLog entity = new TechnicianCreditLog();
        entity.setTechnicianId(id);
        entity.setChangeScore(log.getChangeScore());
        entity.setReason(StringUtils.hasText(log.getReason()) ? log.getReason() : "信用分调整");
        entity.setBizType(log.getBizType());
        creditLogMapper.insert(entity);
        return getCredit(id);
    }

    @Override
    public Long countTechnicians() {
        Long n = technicianMapper.selectCount(new LambdaQueryWrapper<Technician>().eq(Technician::getIsDeleted, 0));
        return n == null ? 0L : n;
    }

    // ==================== 私有辅助 ====================

    private Technician getEntity(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Technician technician = technicianMapper.selectById(id);
        if (technician == null) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_NOT_FOUND);
        }
        return technician;
    }

    private void insertQualifications(Long technicianId, List<QualificationSaveReq> qualifications) {
        insertQualifications(technicianId, qualifications, QUAL_PENDING);
    }

    private void insertQualifications(Long technicianId, List<QualificationSaveReq> qualifications, int qualStatus) {
        for (QualificationSaveReq q : qualifications) {
            if (q.getType() == null || q.getType() < 1 || q.getType() > 3
                    || !StringUtils.hasText(q.getFileUrl())) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(),
                        "资质材料类型仅支持 1身份证/2健康证/3技能证书，且 fileUrl 必填");
            }
            TechnicianQualification entity = new TechnicianQualification();
            entity.setTechnicianId(technicianId);
            entity.setQualType(q.getType());
            entity.setFileUrl(q.getFileUrl());
            entity.setStatus(qualStatus);
            qualificationMapper.insert(entity);
        }
    }

    /** 列表页轻量 DTO（不含扩展明细） */
    private TechnicianDTO toListDto(Technician t) {
        TechnicianDTO dto = new TechnicianDTO();
        dto.setId(t.getId());
        dto.setPhone(maskPhone(t.getPhone()));
        dto.setNickname(t.getNickname());
        dto.setAvatar(t.getAvatar());
        dto.setRealName(t.getRealName());
        dto.setSkillTags(splitTags(t.getSkillTags()));
        dto.setIntroduce(t.getIntroduce());
        dto.setDetailRich(t.getDetailRich());
        dto.setCityCode(t.getCityCode());
        dto.setProvince(t.getProvince());
        dto.setEthnicity(t.getEthnicity());
        dto.setEducation(t.getEducation());
        dto.setHeightCm(t.getHeightCm());
        dto.setWeightKg(t.getWeightKg());
        dto.setStoreId(t.getStoreId());
        dto.setStoreName(t.getStoreId() == null ? null : findStoreName(t.getStoreId()));
        dto.setStoreAddress(t.getStoreId() == null ? null : findStoreAddress(t.getStoreId()));
        dto.setStatus(t.getStatus());
        dto.setCreditScore(t.getCreditScore());
        dto.setAvgScore(t.getAvgScore());
        dto.setOrderCount(t.getOrderCount());
        dto.setReviewCount(t.getReviewCount());
        dto.setLikeCount(t.getLikeCount());
        dto.setOnlineStatus(t.getOnlineStatus());
        dto.setCommissionRatio(t.getCommissionRatio());
        dto.setCreateTime(t.getCreateTime());
        return dto;
    }

    /** 门店名称（挂靠展示；门店不存在/停用也返回名称便于运营识别） */
    private String findStoreName(Long storeId) {
        Store store = findStore(storeId);
        return store == null ? null : store.getStoreName();
    }

    /** 门店地址（C 端详情页展示） */
    private String findStoreAddress(Long storeId) {
        Store store = findStore(storeId);
        return store == null ? null : store.getAddress();
    }

    private Store findStore(Long storeId) {
        if (storeId == null) {
            return null;
        }
        return storeMapper.selectById(storeId);
    }

    /** 详情 DTO（含资质/相册/时段/服务项目/资质徽章） */
    private TechnicianDTO toDetailDto(Long id) {
        Technician t = getEntity(id);
        TechnicianDTO dto = toListDto(t);
        dto.setQualifications(getQualifications(id));
        dto.setAlbum(albumMapper.selectList(
                        new LambdaQueryWrapper<TechnicianAlbum>()
                                .eq(TechnicianAlbum::getTechnicianId, id)
                                .orderByAsc(TechnicianAlbum::getSort))
                .stream().map(TechnicianAlbum::getImgUrl).collect(Collectors.toList()));
        dto.setSchedule(getSchedule(id));
        Map<Long, String> categoryNames = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName, (a, b) -> a));
        // 服务项目按技师擅长分类（skillTags → 分类映射）下发，不做模糊匹配
        List<String> tags = splitTags(t.getSkillTags());
        List<Long> categoryIds = tags.stream()
                .map(TAG_CATEGORY_MAP::get)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        LambdaQueryWrapper<ServiceItem> itemQw = new LambdaQueryWrapper<ServiceItem>()
                .eq(ServiceItem::getStatus, 1)
                .eq(ServiceItem::getIsDeleted, 0);
        if (!categoryIds.isEmpty()) {
            itemQw.in(ServiceItem::getCategoryId, categoryIds);
        } else {
            itemQw.eq(ServiceItem::getId, -1L);
        }
        dto.setServiceItems(itemMapper.selectList(itemQw.orderByAsc(ServiceItem::getCategoryId, ServiceItem::getId))
                .stream().map(item -> toItemDto(item, categoryNames)).collect(Collectors.toList()));
        dto.setQualificationBadges(buildQualificationBadges(id));
        return dto;
    }

    /** 通过审核的资质 → 徽章文案（C 端展示：实名认证/健康证/技能证书） */
    private List<String> buildQualificationBadges(Long id) {
        return getQualifications(id).stream()
                .filter(q -> q.getStatus() != null && q.getStatus() == 1)
                .map(q -> switch (q.getType()) {
                    case 1 -> "实名认证";
                    case 2 -> "健康证";
                    case 3 -> "技能证书";
                    default -> null;
                })
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
    }

    private ServiceItemDTO toItemDto(ServiceItem item, Map<Long, String> categoryNames) {
        ServiceItemDTO dto = new ServiceItemDTO();
        dto.setId(item.getId());
        dto.setCategoryId(item.getCategoryId());
        dto.setCategoryName(categoryNames.get(item.getCategoryId()));
        dto.setName(item.getName());
        dto.setDurationMin(item.getDurationMin());
        dto.setPrice(item.getPrice());
        dto.setIntroduce(item.getIntroduce());
        dto.setStatus(item.getStatus());
        return dto;
    }

    private QualificationDTO toQualDto(TechnicianQualification q) {
        QualificationDTO dto = new QualificationDTO();
        dto.setId(q.getId());
        dto.setType(q.getQualType());
        dto.setFileUrl(q.getFileUrl());
        dto.setStatus(q.getStatus());
        dto.setRemark(q.getRemark());
        return dto;
    }

    private ScheduleDTO toScheduleDto(TechnicianSchedule s) {
        ScheduleDTO dto = new ScheduleDTO();
        dto.setDate(s.getScheduleDate() == null ? null : s.getScheduleDate().toString());
        dto.setStartTime(s.getStartTime());
        dto.setEndTime(s.getEndTime());
        return dto;
    }

    private CreditLogDTO toCreditLogDto(TechnicianCreditLog log) {
        CreditLogDTO dto = new CreditLogDTO();
        dto.setId(log.getId());
        dto.setChangeScore(log.getChangeScore());
        dto.setReason(log.getReason());
        dto.setBizType(log.getBizType());
        dto.setCreateTime(log.getCreateTime());
        return dto;
    }

    private String joinTags(List<String> tags) {
        if (tags == null) {
            return null;
        }
        return String.join(",", tags.stream().filter(StringUtils::hasText).collect(Collectors.toList()));
    }

    private List<String> splitTags(String tags) {
        if (!StringUtils.hasText(tags)) {
            return new ArrayList<>();
        }
        return List.of(tags.split(","));
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
