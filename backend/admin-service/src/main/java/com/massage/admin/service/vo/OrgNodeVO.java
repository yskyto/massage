package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 组织结构节点 VO（树形：children 递归）
 */
@Data
public class OrgNodeVO implements Serializable {

    private Long id;

    private Long parentId;

    /** 组织编码 */
    private String orgCode;

    /** 组织名称 */
    private String orgName;

    /** 1 总部，2 大区，3 城市，4 片区 */
    private Integer orgType;

    /** 城市编码（org_type=3 时映射业务城市编码） */
    private String cityCode;

    /** 负责人 */
    private String leader;

    /** 负责人电话 */
    private String leaderPhone;

    /** 排序 */
    private Integer sort;

    /** 1 启用，0 停用 */
    private Integer status;

    private LocalDateTime createTime;

    /** 子组织 */
    private List<OrgNodeVO> children;
}
