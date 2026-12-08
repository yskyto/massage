package com.massage.user.api;

import com.massage.user.api.dto.AdminUserPageReq;
import com.massage.user.api.dto.AdminUserStatusReq;
import com.massage.user.api.dto.AuthReq;
import com.massage.user.api.dto.LoginDTO;
import com.massage.user.api.dto.TokenValidateReq;
import com.massage.user.api.dto.UserAddressDTO;
import com.massage.user.api.dto.UserAddressSaveReq;
import com.massage.user.api.dto.UserAdminDetailDTO;
import com.massage.user.api.dto.UserDTO;
import com.massage.user.api.dto.UserPageResult;
import com.massage.common.result.MassageResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 用户服务 RPC 契约门面：服务间调用（Feign 代理）与实现方（UserFacadeImpl）共用本接口。
 * 路径与签名唯一来源于本接口注解；实现方 implements 本接口即被 Spring MVC 注册同一映射，
 * 类上无需再写 @RequestMapping。
 * <p>领域边界：user-service 只承载 C 端用户能力（认证 / 实名 / 地址 / 管理端用户查询）。
 * 管理端认证（账号/角色/权限）属 admin-service 领域（massage_admin 库），不在本契约内；
 * 本契约面向聚合服务：client-service（C 端接口）与 admin-service（管理端用户数据）经 Feign 调用。
 */
@FeignClient(name = "user-service", contextId = "userServiceClient")
public interface UserFeignFacade {

    // ---------- C 端认证（client-service 聚合出 HTTP 接口） ----------

    /** 发送短信验证码（开发期 mock 直接返回；生产替换短信网关） */
    @PostMapping("/user/auth/sms-code")
    MassageResult<String> sendSmsCode(@RequestBody AuthReq req);

    /** 注册并自动登录 */
    @PostMapping("/user/auth/register")
    MassageResult<LoginDTO> register(@RequestBody AuthReq req);

    /** 验证码登录 */
    @PostMapping("/user/auth/login")
    MassageResult<LoginDTO> login(@RequestBody AuthReq req);

    /** 当前登录用户（token 换用户信息） */
    @PostMapping("/user/auth/me")
    MassageResult<UserDTO> me(@RequestBody AuthReq req);

    /** 实名认证（token 换 userId；开发期 mock 通过） */
    @PostMapping("/user/auth/real-auth")
    MassageResult<UserDTO> realAuth(@RequestBody AuthReq req);

    // ---------- 地址（C 端用户数据，归属由 userId 校验） ----------

    /** 查询用户地址列表（默认地址优先） */
    @GetMapping("/user/{userId}/addresses")
    MassageResult<List<UserAddressDTO>> getUserAddressList(@PathVariable("userId") Long userId);

    /** 新增地址（设为默认时自动清理旧默认） */
    @PostMapping("/user/{userId}/addresses")
    MassageResult<UserAddressDTO> addAddress(@PathVariable("userId") Long userId, @RequestBody UserAddressSaveReq req);

    /** 更新地址（校验归属；设为默认时自动清理旧默认） */
    @PutMapping("/user/{userId}/addresses/{id}")
    MassageResult<UserAddressDTO> updateAddress(@PathVariable("userId") Long userId,
                                                @PathVariable("id") Long id,
                                                @RequestBody UserAddressSaveReq req);

    /** 删除地址（逻辑删除，校验归属） */
    @DeleteMapping("/user/{userId}/addresses/{id}")
    MassageResult<Void> deleteAddress(@PathVariable("userId") Long userId, @PathVariable("id") Long id);

    // ---------- 会话与用户查询（聚合服务通用） ----------

    /** 会话校验：token 换 userId（聚合服务登录态校验） */
    @PostMapping("/user/session/validate")
    MassageResult<Long> validateToken(@RequestBody TokenValidateReq req);

    /** 按 ID 查询用户 */
    @GetMapping("/user/{id}")
    MassageResult<UserDTO> getUserById(@PathVariable("id") Long id);

    /** 按 ID 查询真实手机号（仅内部 Feign 使用：登录态 token→userId→手机号，用于定位技师等身份关联；不进网关路由） */
    @GetMapping("/user/{id}/phone")
    MassageResult<String> getPhoneById(@PathVariable("id") Long id);

    // ---------- 管理端用户数据（admin-service 聚合；鉴权在 admin-service 完成） ----------

    /** 管理端用户分页查询（数据权限收窄由本服务按 dataScope/cityCode 执行） */
    @PostMapping("/admin/users/page")
    MassageResult<UserPageResult> pageUsers(@RequestBody AdminUserPageReq req);

    /** 管理端用户详情（含管理端字段与地址列表） */
    @GetMapping("/admin/users/{id}")
    MassageResult<UserAdminDetailDTO> getAdminUserDetail(@PathVariable("id") Long id);

    /** 管理端用户状态变更：1 正常 / 0 禁用 */
    @PostMapping("/admin/users/{id}/status")
    MassageResult<Void> updateUserStatus(@PathVariable("id") Long id, @RequestBody AdminUserStatusReq req);

    /** C 端用户总数（BI 看板，F1） */
    @GetMapping("/user/count")
    MassageResult<Long> countUsers();
}
