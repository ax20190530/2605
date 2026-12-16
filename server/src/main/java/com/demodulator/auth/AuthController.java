package com.demodulator.auth;

import com.demodulator.common.BusinessException;
import com.demodulator.common.Result;
import com.demodulator.log.LogService;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import java.time.format.DateTimeFormatter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录 / 登出 / 当前会话
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysUserRepository userRepository;
    private final TokenService tokenService;
    private final LogService logService;

    public AuthController(SysUserRepository userRepository, TokenService tokenService, LogService logService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.logService = logService;
    }

    public static class LoginRequest {
        @NotBlank(message = "请输入账号")
        public String username;
        @NotBlank(message = "请输入密码")
        public String password;

        public LoginRequest() {
        }

        public String username() {
            return username;
        }

        public String password() {
            return password;
        }
    }

    public static class LoginResponse {
        public final String token;
        public final String username;
        public final String role;
        public final String roleLabel;
        public final long loginAt;
        public final String tokenExpireAt;

        public LoginResponse(String token, String username, String role, String roleLabel,
                             long loginAt, String tokenExpireAt) {
            this.token = token;
            this.username = username;
            this.role = role;
            this.roleLabel = roleLabel;
            this.loginAt = loginAt;
            this.tokenExpireAt = tokenExpireAt;
        }

        public String token() {
            return token;
        }

        public String username() {
            return username;
        }

        public String role() {
            return role;
        }

        public String roleLabel() {
            return roleLabel;
        }

        public long loginAt() {
            return loginAt;
        }

        public String tokenExpireAt() {
            return tokenExpireAt;
        }
    }

    public static class Profile {
        public final String username;
        public final String role;
        public final String roleLabel;

        public Profile(String username, String role, String roleLabel) {
            this.username = username;
            this.role = role;
            this.roleLabel = roleLabel;
        }

        public String username() {
            return username;
        }

        public String role() {
            return role;
        }

        public String roleLabel() {
            return roleLabel;
        }
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        String username = request.username().trim();
        SysUser user = userRepository.findByUsername(username)
                .filter(u -> Boolean.TRUE.equals(u.getEnabled()))
                .filter(u -> u.getPassword().equalsIgnoreCase(TokenService.sha256(request.password())))
                .orElseThrow(() -> new BusinessException(401, "账号或密码不正确，请重新输入"));

        SysToken token = tokenService.issue(user);
        logService.record("登录鉴权", "INFO",
                "用户 " + user.getUsername() + "（" + user.getRoleLabel() + "）登录成功");
        return Result.ok(new LoginResponse(token.getToken(), user.getUsername(), user.getRole(),
                user.getRoleLabel(), System.currentTimeMillis(), token.getExpireAt().format(FULL)));
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        String token = TokenSupport.resolve(request);
        if (token != null) {
            String username = tokenService.validate(token)
                    .map(SysToken::getUsername)
                    .orElse("unknown");
            tokenService.revoke(token);
            logService.record("登录鉴权", "INFO", "用户 " + username + " 退出登录");
        }
        return Result.ok();
    }

    @GetMapping("/profile")
    public Result<Profile> profile(HttpServletRequest request) {
        String token = TokenSupport.resolve(request);
        return tokenService.validate(token)
                .map(t -> Result.ok(new Profile(t.getUsername(), t.getRole(), t.getRoleLabel())))
                .orElseThrow(() -> new BusinessException(401, "未登录或登录已过期，请重新登录"));
    }
}
