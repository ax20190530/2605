package com.demodulator.ops;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StateLogRepository extends JpaRepository<StateLog, Long> {

    List<StateLog> findByOrderByLogTimeDescIdDesc(Pageable pageable);
}
