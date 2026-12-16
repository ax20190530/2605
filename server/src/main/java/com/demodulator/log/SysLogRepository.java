package com.demodulator.log;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SysLogRepository extends JpaRepository<SysLog, Long>, JpaSpecificationExecutor<SysLog> {

    List<SysLog> findByOrderByLogTimeDescIdDesc(Pageable pageable);

    List<SysLog> findByApiTrueOrderByLogTimeDescIdDesc(Pageable pageable);

    List<SysLog> findByApiTrueAndTypeOrderByLogTimeDescIdDesc(String type, Pageable pageable);
}
