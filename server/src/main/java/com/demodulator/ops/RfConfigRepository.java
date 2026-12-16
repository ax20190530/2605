package com.demodulator.ops;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RfConfigRepository extends JpaRepository<RfConfig, Integer> {

    List<RfConfig> findAllByOrderByChAsc();
}
