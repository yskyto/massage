package com.massage.admin.service;

import com.massage.admin.service.vo.AccountPageResult;
import com.massage.admin.service.vo.AdminAccountCreateReq;
import com.massage.admin.service.vo.AdminAccountUpdateReq;
import com.massage.admin.service.vo.AdminAccountVO;

/**
 * 管理端账号服务（massage_admin.t_admin_user）：账号 CRUD、角色绑定、启停、重置密码。
 * 领域隔离：管理端账号属于 admin-service 领域，不依赖 user-service。
 */
public interface AdminAccountService {

    /** 账号分页（username 模糊；返回账号 + 角色 + 数据范围） */
    AccountPageResult page(Integer page, Integer size, String keyword);

    /** 创建账号并绑定角色 */
    AdminAccountVO create(AdminAccountCreateReq req);

    /** 编辑账号基本信息并重绑角色 */
    AdminAccountVO update(Long id, AdminAccountUpdateReq req);

    /** 启用 / 禁用账号 */
    void updateStatus(Long id, Integer status);

    /** 重置密码 */
    void resetPassword(Long id, String newPassword);
}
