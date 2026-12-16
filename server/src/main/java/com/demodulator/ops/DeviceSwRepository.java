package com.demodulator.ops;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceSwRepository extends JpaRepository<DeviceSw, Long> {

    List<DeviceSw> findAllByOrderBySortOrderAsc();
}
