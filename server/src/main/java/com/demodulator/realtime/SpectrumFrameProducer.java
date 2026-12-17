package com.demodulator.realtime;

import com.demodulator.recon.ReconBand;
import com.demodulator.recon.ReconBandRepository;
import com.demodulator.recon.ReconSignal;
import com.demodulator.recon.ReconSignalRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * 频谱帧生成器：按启用通道的频段与自动侦察结果在服务端合成频谱曲线，
 * 由 RealtimeScheduler 以 topic=spectrum 推送，前端不再本地定时生成。
 */
@Component
public class SpectrumFrameProducer {

    /** 每条曲线固定 1025 个频点，与前端频率表长度一致 */
    private static final int POINTS = 1025;

    private final ReconBandRepository bandRepository;
    private final ReconSignalRepository signalRepository;

    /** 每个射频通道独立的递增帧号，SpectrumViewer 要求帧号严格递增 */
    private final Map<Integer, AtomicLong> sequences = new ConcurrentHashMap<>();

    public SpectrumFrameProducer(ReconBandRepository bandRepository, ReconSignalRepository signalRepository) {
        this.bandRepository = bandRepository;
        this.signalRepository = signalRepository;
    }

    public static class SpectrumFrame {
        public final Integer rf;
        public final long sequence;
        public final long timestampMs;
        public final List<Double> amplitudes;

        public SpectrumFrame(Integer rf, long sequence, long timestampMs, List<Double> amplitudes) {
            this.rf = rf;
            this.sequence = sequence;
            this.timestampMs = timestampMs;
            this.amplitudes = amplitudes;
        }

        public Integer getRf() {
            return rf;
        }

        public long getSequence() {
            return sequence;
        }

        public long getTimestampMs() {
            return timestampMs;
        }

        public List<Double> getAmplitudes() {
            return amplitudes;
        }
    }

    private static class Peak {
        final double freq;
        final double bw;
        final double level;

        Peak(double freq, double bw, double level) {
            this.freq = freq;
            this.bw = bw;
            this.level = level;
        }
    }

    /** 杂散波峰网格：[频段内相对位置, 相对带宽, 电平 dBm] */
    private static final double[][] SPUR_GRID = {
            {0.12, 0.018, -72}, {0.27, 0.012, -78}, {0.44, 0.02, -74},
            {0.61, 0.01, -82}, {0.78, 0.016, -76}, {0.9, 0.012, -80}
    };

    private static final double[] SPUR_OFFSETS = {-2.05, -1.3, 1.35, 2.1};

    /** 生成本轮所有启用通道的频谱帧（按通道号升序） */
    public List<SpectrumFrame> nextFrames() {
        List<SpectrumFrame> frames = new ArrayList<>();
        List<ReconBand> bands = bandRepository.findAll(Sort.by("id"));
        List<ReconSignal> allSignals = signalRepository.findAllByOrderByIdAsc();
        long timestampMs = System.currentTimeMillis();
        for (ReconBand band : bands) {
            if (!Boolean.TRUE.equals(band.getEnabled()) || band.getId() == null) {
                continue;
            }
            List<ReconSignal> signals = allSignals.stream()
                    .filter(s -> band.getId().equals(s.getRf()))
                    .collect(Collectors.toList());
            frames.add(buildFrame(band, signals, timestampMs));
        }
        return frames;
    }

    private SpectrumFrame buildFrame(ReconBand band, List<ReconSignal> signals, long timestampMs) {
        double startMHz = band.getStartFreq() == null ? 0D : band.getStartFreq();
        double endMHz = band.getEndFreq() == null ? 0D : band.getEndFreq();
        double centerMHz = (startMHz + endMHz) / 2D;
        double spanMHz = endMHz - startMHz;

        /* 与前端 SpectrumPanel 的波峰构造保持一致：主峰 + 主峰两侧次峰 + 频段内杂散 */
        List<Peak> peaks = new ArrayList<>();
        for (ReconSignal signal : signals) {
            double freq = signal.getFreq() == null ? 0D : signal.getFreq();
            double bw = signal.getBw() == null ? 0D : signal.getBw();
            double level = signal.getLevel() == null ? 0D : signal.getLevel();
            peaks.add(new Peak(freq, bw, level));
            double spurBw = Math.max(bw * 0.35, 60);
            for (int j = 0; j < SPUR_OFFSETS.length; j++) {
                peaks.add(new Peak(freq + SPUR_OFFSETS[j] * bw, spurBw, level - 8 - j * 3));
            }
        }
        for (double[] spur : SPUR_GRID) {
            peaks.add(new Peak((startMHz + spur[0] * spanMHz) * 1000D, spanMHz * 1000D * spur[1], spur[2]));
        }

        List<Double> amplitudes = new ArrayList<>(POINTS);
        for (int i = 0; i < POINTS; i++) {
            double frequencyKHz = (centerMHz + ((double) i / (POINTS - 1) - 0.5D) * spanMHz) * 1000D;
            double value = -96D + ThreadLocalRandom.current().nextDouble() * 2D;
            for (Peak peak : peaks) {
                double diff = (frequencyKHz - peak.freq) / Math.max(peak.bw, 60D);
                double level = peak.level - 8D * diff * diff;
                if (level > value) {
                    value = level;
                }
            }
            amplitudes.add(Math.round(value * 10D) / 10D);
        }
        long sequence = sequences.computeIfAbsent(band.getId(), key -> new AtomicLong()).incrementAndGet();
        return new SpectrumFrame(band.getId(), sequence, timestampMs, amplitudes);
    }
}
