package com.demodulator.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 登录令牌服务：UUID token 落库，默认有效期 8 小时
 */
@Service
public class TokenService {

    private static final Duration TTL = Duration.ofHours(8);

    private final SysTokenRepository tokenRepository;

    public TokenService(SysTokenRepository tokenRepository) {
        this.tokenRepository = tokenRepository;
    }

    @Transactional
    public SysToken issue(SysUser user) {
        LocalDateTime now = LocalDateTime.now();
        SysToken token = new SysToken();
        token.setToken(UUID.randomUUID().toString().replace("-", ""));
        token.setUsername(user.getUsername());
        token.setRole(user.getRole());
        token.setRoleLabel(user.getRoleLabel());
        token.setLoginAt(now);
        token.setExpireAt(now.plus(TTL));
        token.setActive(true);
        return tokenRepository.save(token);
    }

    public Optional<SysToken> validate(String token) {
        if (token == null || token.trim().isEmpty()) {
            return Optional.empty();
        }
        return tokenRepository.findByToken(token)
                .filter(t -> Boolean.TRUE.equals(t.getActive()))
                .filter(t -> t.getExpireAt().isAfter(LocalDateTime.now()));
    }

    @Transactional
    public void revoke(String token) {
        tokenRepository.findByToken(token).ifPresent(t -> {
            t.setActive(false);
            tokenRepository.save(t);
        });
    }

    public static String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) {
                hex.append(Character.forDigit((value >> 4) & 0xF, 16));
                hex.append(Character.forDigit(value & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }
}
