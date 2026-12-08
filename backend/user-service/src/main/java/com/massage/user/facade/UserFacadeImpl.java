package com.massage.user.facade;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.UserFeignFacade;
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
import com.massage.user.auth.SmsCodeService;
import com.massage.user.auth.TokenService;
import com.massage.user.entity.UserAddress;
import com.massage.user.service.AddressService;
import com.massage.user.service.UserService;
import com.massage.user.service.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户服务内部 RPC 门面：implements UserFeignFacade，路径/签名契约由接口单源定义，
 * Spring MVC 从接口继承映射（类上无需 @RequestMapping，方法上无需重复注解）。
 * 真实查库：t_user / t_user_address。
 * 领域边界：user-service 只承载 C 端用户能力（认证 / 实名 / 地址 / 管理端用户数据查询），
 * 不承载管理端认证（账号/角色/权限）——管理端认证属 admin-service（massage_admin 库）。
 */
@RestController
@RequiredArgsConstructor
public class UserFacadeImpl implements UserFeignFacade {

    private final UserService userService;
    private final AddressService addressService;
    private final SmsCodeService smsCodeService;
    private final TokenService tokenService;

    // ---------- C 端认证 ----------

    @Override
    public MassageResult<String> sendSmsCode(AuthReq req) {
        if (req == null || !StringUtils.hasText(req.getPhone())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(smsCodeService.send(req.getPhone()));
    }

    @Override
    public MassageResult<LoginDTO> register(AuthReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(toLoginDto(userService.register(req.getPhone(), req.getSmsCode())));
    }

    @Override
    public MassageResult<LoginDTO> login(AuthReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(toLoginDto(userService.login(req.getPhone(), req.getSmsCode())));
    }

    @Override
    public MassageResult<UserDTO> me(AuthReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Long userId = resolveUserId(req.getToken());
        return MassageResult.success(userService.getById(userId));
    }

    @Override
    public MassageResult<UserDTO> realAuth(AuthReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Long userId = resolveUserId(req.getToken());
        return MassageResult.success(userService.realAuth(userId, req.getRealName(), req.getIdCard()));
    }

    // ---------- 地址 ----------

    @Override
    public MassageResult<List<UserAddressDTO>> getUserAddressList(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(addressService.list(userId));
    }

    @Override
    public MassageResult<UserAddressDTO> addAddress(Long userId, UserAddressSaveReq req) {
        if (userId == null || userId <= 0 || req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(addressService.add(userId, toEntity(req)));
    }

    @Override
    public MassageResult<UserAddressDTO> updateAddress(Long userId, Long id, UserAddressSaveReq req) {
        if (userId == null || userId <= 0 || id == null || req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(addressService.update(userId, id, toEntity(req)));
    }

    @Override
    public MassageResult<Void> deleteAddress(Long userId, Long id) {
        if (userId == null || userId <= 0 || id == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        addressService.delete(userId, id);
        return MassageResult.success(null);
    }

    // ---------- 会话与用户查询 ----------

    @Override
    public MassageResult<Long> validateToken(TokenValidateReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Long userId = tokenService.resolve(req.getToken());
        if (userId == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        // 账号可用性：管理端禁用（status=0）后即时生效，与网关"token 有效性"形成两层防线
        if (!userService.checkEnabled(userId)) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return MassageResult.success(userId);
    }

    @Override
    public MassageResult<UserDTO> getUserById(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(userService.getById(id));
    }

    @Override
    public MassageResult<String> getPhoneById(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(userService.getPhoneById(id));
    }

    // ---------- 管理端用户数据 ----------

    @Override
    public MassageResult<UserPageResult> pageUsers(AdminUserPageReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(userService.pageUsers(req));
    }

    @Override
    public MassageResult<UserAdminDetailDTO> getAdminUserDetail(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(userService.getAdminDetail(id));
    }

    @Override
    public MassageResult<Void> updateUserStatus(Long id, AdminUserStatusReq req) {
        if (id == null || id <= 0 || req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        userService.updateStatus(id, req.getStatus());
        return MassageResult.success(null);
    }

    private Long resolveUserId(String token) {
        Long userId = tokenService.resolve(token);
        if (userId == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return userId;
    }

    private LoginDTO toLoginDto(LoginVO vo) {
        LoginDTO dto = new LoginDTO();
        dto.setToken(vo.getToken());
        dto.setUser(vo.getUser());
        return dto;
    }

    private UserAddress toEntity(UserAddressSaveReq req) {
        UserAddress address = new UserAddress();
        address.setCityCode(req.getCityCode());
        address.setAddressDetail(req.getAddressDetail());
        address.setLongitude(req.getLongitude());
        address.setLatitude(req.getLatitude());
        address.setContactName(req.getContactName());
        address.setContactPhone(req.getContactPhone());
        address.setIsDefault(req.getIsDefault() == null ? 0 : req.getIsDefault());
        return address;
    }

    @Override
    public MassageResult<Long> countUsers() {
        return MassageResult.success(userService.countUsers());
    }
}
