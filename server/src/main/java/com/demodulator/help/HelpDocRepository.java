package com.demodulator.help;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HelpDocRepository extends JpaRepository<HelpDoc, Long> {

    Optional<HelpDoc> findByDocKey(String docKey);
}
