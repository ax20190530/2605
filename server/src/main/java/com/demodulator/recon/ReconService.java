package com.demodulator.recon;

import com.demodulator.command.CommandService;
import com.demodulator.common.BusinessException;
import com.demodulator.log.LogService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 自动侦察：侦察结果列表、频谱概览、通道频段配置、自动侦察日志
 */
@Service
public class ReconService {

    private final ReconSignalRepository signalRepository;
    private final ReconBandRepository bandRepository;
    private final LogService logService;
    private final CommandService commandService;

    public ReconService(ReconSignalRepository signalRepository, ReconBandRepository bandRepository,
                        LogService logService, CommandService commandService) {
        this.signalRepository = signalRepository;
        this.bandRepository = bandRepository;
        this.logService = logService;
        this.commandService = commandService;
    }

    public static class SignalPoint {
        public final Long id;
        public final Long freq;
        public final Long bw;
        public final Double snr;
        public final Integer level;
        public final String carrier;
        public final String status;

        public SignalPoint(Long id, Long freq, Long bw, Double snr, Integer level, String carrier,
                           String status) {
            this.id = id;
            this.freq = freq;
            this.bw = bw;
            this.snr = snr;
            this.level = level;
            this.carrier = carrier;
            this.status = status;
        }

        public Long id() {
            return id;
        }

        public Long freq() {
            return freq;
        }

        public Long bw() {
            return bw;
        }

        public Double snr() {
            return snr;
        }

        public Integer level() {
            return level;
        }

        public String carrier() {
            return carrier;
        }

        public String status() {
            return status;
        }
    }

    public static class SpectrumView {
        public final Integer rf;
        public final Long centerFreq;
        public final Long span;
        public final String unit;
        public final int signalCount;
        public final List<SignalPoint> signals;

        public SpectrumView(Integer rf, Long centerFreq, Long span, String unit, int signalCount,
                            List<SignalPoint> signals) {
            this.rf = rf;
            this.centerFreq = centerFreq;
            this.span = span;
            this.unit = unit;
            this.signalCount = signalCount;
            this.signals = signals;
        }

        public Integer rf() {
            return rf;
        }

        public Long centerFreq() {
            return centerFreq;
        }

        public Long span() {
            return span;
        }

        public String unit() {
            return unit;
        }

        public int signalCount() {
            return signalCount;
        }

        public List<SignalPoint> signals() {
            return signals;
        }
    }

    public static class BandRequest {
        public Integer id;
        public Boolean enabled;
        public Double start;
        public Double end;
        public String mode;
        public String startUnit;
        public String endUnit;

        public BandRequest() {
        }

        public Integer id() {
            return id;
        }

        public Boolean enabled() {
            return enabled;
        }

        public Double start() {
            return start;
        }

        public Double end() {
            return end;
        }

        public String mode() {
            return mode;
        }

        public String startUnit() {
            return startUnit;
        }

        public String endUnit() {
            return endUnit;
        }
    }

    public static class BandSaveResult {
        public final List<ReconBand> bands;
        public final int enabledCount;
        public final String log;
        public final CommandService.CommandState command;

        public BandSaveResult(List<ReconBand> bands, int enabledCount, String log,
                              CommandService.CommandState command) {
            this.bands = bands;
            this.enabledCount = enabledCount;
            this.log = log;
            this.command = command;
        }

        public List<ReconBand> bands() {
            return bands;
        }

        public int enabledCount() {
            return enabledCount;
        }

        public String log() {
            return log;
        }

        public CommandService.CommandState command() {
            return command;
        }
    }

    public List<ReconSignal> signals(Integer rf) {
        return rf == null ? signalRepository.findAllByOrderByIdAsc() : signalRepository.findByRfOrderByIdAsc(rf);
    }

    /** 频谱概览：以通道频段配置为中心，返回该射频通道下的信号点 */
    public SpectrumView spectrum(Integer rf) {
        int rfChannel = rf == null ? 1 : rf;
        List<ReconSignal> signals = signalRepository.findByRfOrderByIdAsc(rfChannel);
        ReconBand band = bandRepository.findById(rfChannel).orElse(null);
        long center = signals.isEmpty()
                ? (band == null ? 0L : Math.round(band.getStartFreq() * 1000))
                : signals.get(0).getFreq();
        long span = band == null ? 0L : Math.round((band.getEndFreq() - band.getStartFreq()) * 1000);
        List<SignalPoint> points = new ArrayList<>();
        signals.forEach(s -> points.add(new SignalPoint(s.getId(), s.getFreq(), s.getBw(), s.getSnr(),
                s.getLevel(), s.getCarrier(), s.getStatus())));
        return new SpectrumView(rfChannel, center, span, "kHz", points.size(), points);
    }

    public List<ReconBand> bands() {
        return bandRepository.findAll(Sort.by("id"));
    }

    @Transactional
    public BandSaveResult saveBands(List<BandRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new BusinessException("频段配置不能为空");
        }
        List<ReconBand> saved = new ArrayList<>();
        int enabledCount = 0;
        for (BandRequest request : requests) {
            boolean enabled = Boolean.TRUE.equals(request.enabled());
            if (enabled) {
                if (request.start() == null || request.start() < 0
                        || request.end() == null || request.end() <= request.start()) {
                    throw new BusinessException("通道 " + request.id() + " 频段无效：开始频点须小于结束频点");
                }
                enabledCount++;
            }
            ReconBand band = bandRepository.findById(request.id() == null ? -1 : request.id())
                    .orElseThrow(() -> new BusinessException("通道 " + request.id() + " 频段配置不存在"));
            band.setEnabled(enabled);
            if (request.start() != null) {
                band.setStartFreq(request.start());
            }
            if (request.end() != null) {
                band.setEndFreq(request.end());
            }
            band.setMode(request.mode() == null || request.mode().trim().isEmpty() ? band.getMode() : request.mode());
            if (request.startUnit() != null && !request.startUnit().trim().isEmpty()) {
                band.setStartUnit(request.startUnit());
            }
            if (request.endUnit() != null && !request.endUnit().trim().isEmpty()) {
                band.setEndUnit(request.endUnit());
            }
            saved.add(bandRepository.save(band));
        }
        String message = "频段配置已保存，启用 " + enabledCount + " 个通道";
        logService.record("频谱配置", "INFO", message);
        CommandService.CommandState command = commandService.dispatch("通道频段配置 " + enabledCount + " 路");
        return new BandSaveResult(saved, enabledCount, message, command);
    }

    public List<LogService.LogEntry> logs(int limit) {
        return logService.latest(limit);
    }
}
