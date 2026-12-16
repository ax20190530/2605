package com.demodulator.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SysTokenRepository extends JpaRepository<SysToken, Long> {

    Optional<SysToken> findByToken(String token);

    List<SysToken> findByUsernameAndActiveTrue(String username);
}
