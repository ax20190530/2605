package com.demodulator.acquisition;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcqConfigRepository extends JpaRepository<AcqConfig, Integer> {

    Optional<AcqConfig> findByNo(Integer no);

    List<AcqConfig> findAllByOrderByNoAsc();
}
