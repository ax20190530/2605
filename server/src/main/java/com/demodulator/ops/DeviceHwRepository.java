package com.demodulator.ops;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceHwRepository extends JpaRepository<DeviceHw, Long> {

    List<DeviceHw> findAllByOrderBySortOrderAsc();

    List<DeviceHw> findByGroupKeyOrderBySortOrderAsc(String groupKey);
}
