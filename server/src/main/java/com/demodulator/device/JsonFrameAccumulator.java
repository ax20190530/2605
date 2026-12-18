package com.demodulator.device;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * TCP 字节流 JSON 分帧：按 [] / {} 嵌套深度与字符串转义识别完整 JSON 报文，
 * 累积字节后再按 UTF-8 解码，避免多字节中文被拆包截断导致乱码。
 */
public class JsonFrameAccumulator {

    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private int depth;
    private boolean inString;
    private boolean escaping;

    public List<String> append(byte[] data, int length) {
        List<String> frames = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            byte b = data[i];
            if (depth == 0) {
                if (b == '[' || b == '{') {
                    buffer.reset();
                    depth = 1;
                    inString = false;
                    escaping = false;
                    buffer.write(b);
                }
                // 报文之间的空白/换行等非 JSON 起始字节直接忽略
                continue;
            }
            buffer.write(b);
            if (inString) {
                if (escaping) {
                    escaping = false;
                } else if (b == '\\') {
                    escaping = true;
                } else if (b == '"') {
                    inString = false;
                }
                continue;
            }
            if (b == '"') {
                inString = true;
            } else if (b == '[' || b == '{') {
                depth++;
            } else if (b == ']' || b == '}') {
                depth--;
                if (depth == 0) {
                    frames.add(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
                    buffer.reset();
                }
            }
        }
        return frames;
    }
}
