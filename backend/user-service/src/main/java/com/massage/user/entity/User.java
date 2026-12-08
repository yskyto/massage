package com.massage.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * C 端用户表（t_user）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_user")
public class User extends BaseEntity {

    /** 手机号（开发期存明文；正式版脱敏存储 + 密文匹配） */
    private String phone;

    /** 昵称 */
    private String nickname;

    /** 头像 URL */
    private String avatar;

    /** 真实姓名 */
    private String realName;

    /** 身份证 hash，不存明文 */
    private String idCardHash;

    /** 城市编码（数据权限"本城市"归属维度；C 端注册定位后回填） */
    private String cityCode;

    /** 0 未实名，1 已实名 */
    private Integer isRealAuth;

    /** 1 正常，0 禁用 */
    private Integer status;
}
