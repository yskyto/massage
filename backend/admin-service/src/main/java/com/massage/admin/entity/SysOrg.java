package com.massage.admin.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 组织结构节点（massage_admin.t_sys_org）：总部 / 大区 / 城市 / 片区，树形。
 * 城市节点（org_type=3）映射业务城市编码，是数据权限过滤的依据。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_sys_org")
public class SysOrg extends BaseEntity {

    /** 父组织 ID，0=根（总部） */
    private Long parentId;

    /** 组织编码（唯一） */
    private String orgCode;

    /** 组织名称 */
    private String orgName;

    /** 组织类型：1 总部，2 大区，3 城市，4 片区 */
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
}
