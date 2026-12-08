package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端用户详情（含管理端可见字段与地址列表，供 admin-service 聚合展示）
 */
@Data
public class UserAdminDetailDTO implements Serializable {

    private Long id;

    /** 手机号 */
    private String phone;

    /** 昵称 */
    private String nickname;

    /** 头像 URL */
    private String avatar;

    /** 真实姓名（已实名时有值） */
    private String realName;

    /** 城市编码（数据权限"本城市"归属维度） */
    private String cityCode;

    /** 实名状态：0 未实名，1 已实名 */
    private Integer isRealAuth;

    /** 账号状态：1 正常，0 禁用 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** 常用地址列表 */
    private List<UserAddressDTO> addresses;
}
