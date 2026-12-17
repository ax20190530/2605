package com.demodulator.device;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Socket 包结构组包器（参考协议表 7/8/9 与 TcpHeard.java），全部字段小端序：
 * 数据头 0xAAAAAAAA(4，固定值) | 数据长度(4，仅数据内容字节数) | 时间戳(4，秒) |
 * 数据类型(1) | 数据格式(1) | CRC 检验(2，固定 0xAAAA) | 数据内容(N)
 * 头部固定 16 字节，数据长度不超过 65536。
 */
public final class TcpPacketBuilder {

    public static final int DATA_HEADER = 0xAAAAAAAA;
    public static final int HEADER_LENGTH = 16;
    /** 数据类型：通道控守指令（表格8） */
    public static final byte TYPE_CHANNEL_CONTROL = 0x01;
    /** 数据格式：Json 字符串（表格9） */
    public static final byte FORMAT_JSON = 0x02;
    /** CRC 检验固定值 */
    public static final short CRC_FIXED = (short) 0xAAAA;

    private TcpPacketBuilder() {
    }

    /** 通道控守指令包：数据类型 0x01 + 数据格式 0x02（JSON） */
    public static byte[] buildChannelControl(byte[] payload, long timestampSeconds) {
        return build(TYPE_CHANNEL_CONTROL, FORMAT_JSON, payload, timestampSeconds);
    }

    public static byte[] build(byte dataType, byte dataFormat, byte[] payload, long timestampSeconds) {
        byte[] content = payload == null ? new byte[0] : payload;
        ByteBuffer buf = ByteBuffer.allocate(HEADER_LENGTH + content.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(DATA_HEADER);
        buf.putInt(content.length);
        buf.putInt((int) (timestampSeconds & 0xFFFFFFFFL));
        buf.put(dataType);
        buf.put(dataFormat);
        buf.putShort(CRC_FIXED);
        buf.put(content);
        return buf.array();
    }
}
