package com.demodulator.channel;

import com.demodulator.device.TcpJsonMessageEvent;
import com.demodulator.link.LinkRegistry;
import com.demodulator.ws.WsPushService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 设备 TCP 推送的控守通道 JSON 批量数组解析：每次推送 24 路完整快照，
 * 更新 channel 表后立即经 /ws/channel 广播给前端。
 *
 * <p>字段名（完整不缩写）：
 * channelNumber / channelType / centerFrequencyKHz / symbolRateKbps / codeRate /
 * adChannelNumber / carrierType / channelSpecification / frameType /
 * signalToNoiseRatioDB / frequencyOffsetHz / bitErrorRate / frameCount / crcPassRate /
 * levelDBm / securityState / demodulationLocked / decodingLocked /
 * embeddedChannel / transecEnabled。
 */
@Component
public class ChannelTcpSnapshotListener {

    private static final Logger log = LoggerFactory.getLogger(ChannelTcpSnapshotListener.class);

    private final ObjectMapper objectMapper;
    private final ChannelRepository channelRepository;
    private final WsPushService wsPushService;
    private final LinkRegistry linkRegistry;

    public ChannelTcpSnapshotListener(ObjectMapper objectMapper, ChannelRepository channelRepository,
                                      WsPushService wsPushService, LinkRegistry linkRegistry) {
        this.objectMapper = objectMapper;
        this.channelRepository = channelRepository;
        this.wsPushService = wsPushService;
        this.linkRegistry = linkRegistry;
    }

    @EventListener
    @Transactional
    public void onTcpMessage(TcpJsonMessageEvent event) {
        JsonNode root;
        try {
            root = objectMapper.readTree(event.getPayload());
        } catch (Exception ex) {
            log.warn("TCP 控守通道 JSON 解析失败：{}", ex.getMessage());
            return;
        }
        JsonNode array = root;
        if (!root.isArray()) {
            JsonNode wrapped = root.get("channels");
            if (wrapped != null && wrapped.isArray()) {
                array = wrapped;
            } else {
                log.warn("TCP 控守通道推送格式错误：顶层应为 24 路 JSON 数组");
                return;
            }
        }
        if (array.size() != ChannelService.CHANNEL_TOTAL) {
            log.warn("TCP 控守通道推送数量异常：期望 {} 路，实际 {} 路", ChannelService.CHANNEL_TOTAL, array.size());
        }

        List<Channel> updated = new ArrayList<>();
        for (JsonNode node : array) {
            if (node == null || !node.isObject()) {
                continue;
            }
            int channelNumber = node.path("channelNumber").asInt(-1);
            if (channelNumber < 1 || channelNumber > ChannelService.CHANNEL_TOTAL) {
                log.warn("TCP 控守通道推送包含非法通道号：{}", channelNumber);
                continue;
            }
            Channel channel = channelRepository.findById(channelNumber).orElse(null);
            if (channel == null) {
                continue;
            }
            apply(channel, node);
            updated.add(channel);
        }
        if (updated.isEmpty()) {
            return;
        }
        channelRepository.saveAll(updated);
        linkRegistry.touch("channel");
        wsPushService.pushChannel(channelRepository.findAllByOrderByChAsc());
        if (log.isDebugEnabled()) {
            log.debug("TCP 控守通道快照已更新：{} 路", updated.size());
        }
    }

    private void apply(Channel channel, JsonNode node) {
        if (node.has("channelType")) {
            String type = textOrNull(node, "channelType");
            if (type != null) {
                channel.setType(type);
            }
        }
        if (node.has("centerFrequencyKHz")) {
            channel.setFreq(longOrNull(node, "centerFrequencyKHz"));
        }
        if (node.has("symbolRateKbps")) {
            channel.setSRate(longOrNull(node, "symbolRateKbps"));
        }
        if (node.has("codeRate")) {
            channel.setCodeRate(textOrDash(node, "codeRate"));
        }
        if (node.has("adChannelNumber")) {
            Long rf = longOrNull(node, "adChannelNumber");
            channel.setRf(rf == null ? "-" : String.valueOf(rf));
        }
        if (node.has("carrierType")) {
            channel.setCarrier(textOrNull(node, "carrierType"));
        }
        if (node.has("channelSpecification")) {
            channel.setSpec(textOrNull(node, "channelSpecification"));
        }
        if (node.has("frameType")) {
            channel.setFrame(textOrNull(node, "frameType"));
        }
        if (node.has("signalToNoiseRatioDB")) {
            channel.setSnr(doubleOrNull(node, "signalToNoiseRatioDB"));
        }
        if (node.has("frequencyOffsetHz")) {
            channel.setOffset(textOrDash(node, "frequencyOffsetHz"));
        }
        if (node.has("bitErrorRate")) {
            channel.setBer(textOrDash(node, "bitErrorRate"));
        }
        if (node.has("frameCount")) {
            Long frames = longOrNull(node, "frameCount");
            channel.setFrames(frames == null ? 0L : frames);
        }
        if (node.has("crcPassRate")) {
            channel.setCrc(textOrDash(node, "crcPassRate"));
        }
        if (node.has("levelDBm")) {
            channel.setLevel(doubleOrNull(node, "levelDBm"));
        }
        if (node.has("securityState")) {
            channel.setSecState(textOrDash(node, "securityState"));
        }
        if (node.has("demodulationLocked")) {
            channel.setDemod(booleanOrFalse(node, "demodulationLocked"));
        }
        if (node.has("decodingLocked")) {
            channel.setDecode(booleanOrFalse(node, "decodingLocked"));
        }
        if (node.has("embeddedChannel")) {
            channel.setEmbed(yesNo(node, "embeddedChannel"));
        }
        if (node.has("transecEnabled")) {
            channel.setTransec(yesNo(node, "transecEnabled"));
        }
    }

    private static Long longOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asLong();
    }

    private static Double doubleOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            return value.asDouble();
        }
        try {
            return Double.parseDouble(value.asText().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText().trim();
        return text.isEmpty() ? null : text;
    }

    private static String textOrDash(JsonNode node, String field) {
        String text = textOrNull(node, field);
        return text == null ? "-" : text;
    }

    private static boolean booleanOrFalse(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return false;
        }
        if (value.isBoolean()) {
            return value.asBoolean();
        }
        String text = value.asText().trim();
        return "true".equalsIgnoreCase(text) || "锁定".equals(text) || "是".equals(text) || "1".equals(text);
    }

    private static String yesNo(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "否";
        }
        if (value.isBoolean()) {
            return value.asBoolean() ? "是" : "否";
        }
        String text = value.asText().trim();
        if ("是".equals(text) || "否".equals(text)) {
            return text;
        }
        return ("true".equalsIgnoreCase(text) || "1".equals(text)) ? "是" : "否";
    }
}
