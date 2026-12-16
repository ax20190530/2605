package com.demodulator.recon;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconSignalRepository extends JpaRepository<ReconSignal, Long> {

    List<ReconSignal> findByRfOrderByIdAsc(Integer rf);

    List<ReconSignal> findAllByOrderByIdAsc();
}
