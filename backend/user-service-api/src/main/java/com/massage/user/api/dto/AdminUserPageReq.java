package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端用户分页查询请求。
 * 数据权限由聚合服务（admin-service）按 RBAC 会话 + 组织树解析后透传：
 * cityCodes 非空 → 按城市集合 in 过滤（空集合 = 无可见数据）；
 * cityCodes 为 null → 兼容旧模型按 dataScope/cityCode 处理（0 全部 / 1 本城市 / 2 仅本人返回空）。
 */
@Data
public class AdminUserPageReq implements Serializable {

    /** 页码，从 1 开始 */
    private Integer page = 1;

    /** 每页条数，1~100 */
    private Integer size = 10;

    /** 可选：手机号模糊 */
    private String phone;

    /** 可选：实名状态 0/1 */
    private Integer isRealAuth;

    /** 可选：状态 1 正常 0 禁用 */
    private Integer status;

    /** 标准模型：可见城市编码集合（null=全部；空=无可见数据），组织树解析结果 */
    private List<String> cityCodes;

    /** 兼容旧模型：数据范围 0全部 1本城市 2仅本人 */
    private Integer dataScope;

    /** 兼容旧模型：数据范围归属城市（dataScope=1 时生效） */
    private String cityCode;
}
