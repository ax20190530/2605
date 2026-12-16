package com.demodulator.channel;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ChannelRepository extends JpaRepository<Channel, Integer> {

    List<Channel> findAllByOrderByChAsc();

    Optional<Channel> findFirstByFreqIsNullOrderByChAsc();

    long countByFreqIsNotNull();
}
