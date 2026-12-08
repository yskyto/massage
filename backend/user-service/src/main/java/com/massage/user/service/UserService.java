package com.massage.user.service;

import com.massage.user.api.dto.AdminUserPageReq;
import com.massage.user.api.dto.UserAdminDetailDTO;
import com.massage.user.api.dto.UserDTO;
import com.massage.user.api.dto.UserPageResult;
import com.massage.user.service.vo.LoginVO;

/**
 * C 端用户服务：注册登录、实名认证、用户查询、管理端分页/详情/状态
 */
public interface UserService {

    /** 按 ID 查询用户（真实查库） */
    UserDTO getById(Long id);

    /** 按 ID 查询真实手机号（仅内部服务使用，如技师身份定位） */
    String getPhoneById(Long id);

    /** 账号是否可用（存在且 status=1；管理端禁用后即时生效） */
    boolean checkEnabled(Long id);

    /** 手机号 + 验证码注册，自动登录签发 token */
    LoginVO register(String phone, String smsCode);

    /** 手机号 + 验证码登录，签发 token */
    LoginVO login(String phone, String smsCode);

    /** 实名认证（开发期 mock 通过，正式版对接第三方核验） */
    UserDTO realAuth(Long userId, String realName, String idCard);

    /** 管理端用户分页查询（数据权限：dataScope 0 全部 / 1 本城市按 cityCode 过滤） */
    UserPageResult pageUsers(AdminUserPageReq req);

    /** 管理端用户详情（含管理端字段与地址列表） */
    UserAdminDetailDTO getAdminDetail(Long id);

    /** 管理端用户状态变更：1 正常 / 0 禁用 */
    void updateStatus(Long id, Integer status);

    /** C 端用户总数（BI 看板，F1） */
    Long countUsers();
}
