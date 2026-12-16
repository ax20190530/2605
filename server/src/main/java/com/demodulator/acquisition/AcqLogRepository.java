package com.demodulator.acquisition;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcqLogRepository extends JpaRepository<AcqLog, Long> {

    List<AcqLog> findByOrderByLogTimeDescIdDesc(Pageable pageable);
}
