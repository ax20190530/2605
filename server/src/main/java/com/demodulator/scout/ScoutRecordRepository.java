package com.demodulator.scout;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ScoutRecordRepository extends JpaRepository<ScoutRecord, Long>,
        JpaSpecificationExecutor<ScoutRecord> {

    long countByListType(String listType);
}
