package com.demodulator.help;

import com.demodulator.auth.AuthContext;
import com.demodulator.common.BusinessException;
import com.demodulator.log.LogService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 帮助中心：产品说明 / 使用说明富文本读取与保存（对应前端 localStorage 落盘语义的后端持久化）
 */
@Service
public class HelpService {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final HelpDocRepository repository;
    private final LogService logService;

    public HelpService(HelpDocRepository repository, LogService logService) {
        this.repository = repository;
        this.logService = logService;
    }

    public static class HelpDocView {
        public final String key;
        public final String title;
        public final String content;
        public final String updatedAt;
        public final String updatedBy;

        public HelpDocView(String key, String title, String content, String updatedAt, String updatedBy) {
            this.key = key;
            this.title = title;
            this.content = content;
            this.updatedAt = updatedAt;
            this.updatedBy = updatedBy;
        }

        public String key() {
            return key;
        }

        public String title() {
            return title;
        }

        public String content() {
            return content;
        }

        public String updatedAt() {
            return updatedAt;
        }

        public String updatedBy() {
            return updatedBy;
        }
    }

    public static class HelpDocsView {
        public final String product;
        public final String manual;
        public final String updatedAt;
        public final String updatedBy;

        public HelpDocsView(String product, String manual, String updatedAt, String updatedBy) {
            this.product = product;
            this.manual = manual;
            this.updatedAt = updatedAt;
            this.updatedBy = updatedBy;
        }

        public String product() {
            return product;
        }

        public String manual() {
            return manual;
        }

        public String updatedAt() {
            return updatedAt;
        }

        public String updatedBy() {
            return updatedBy;
        }
    }

    public static class SaveRequest {
        public String content;

        public SaveRequest() {
        }

        public String content() {
            return content;
        }
    }

    /** 返回 {product, manual}，前端可直接落到 localStorage 结构 */
    public HelpDocsView docs() {
        HelpDoc product = doc("product");
        HelpDoc manual = doc("manual");
        String updatedAt = latestUpdatedAt(product, manual);
        String updatedBy = product.getUpdatedBy() == null ? manual.getUpdatedBy() : product.getUpdatedBy();
        return new HelpDocsView(product.getContent(), manual.getContent(), updatedAt, updatedBy);
    }

    public HelpDocView docView(String key) {
        HelpDoc doc = doc(key);
        return new HelpDocView(doc.getDocKey(), doc.getTitle(), doc.getContent(),
                doc.getUpdatedAt() == null ? null : doc.getUpdatedAt().format(FULL), doc.getUpdatedBy());
    }

    @Transactional
    public HelpDocView save(String key, String content) {
        HelpDoc doc = doc(key);
        if (content == null) {
            throw new BusinessException("帮助内容不能为空");
        }
        doc.setContent(content);
        doc.setUpdatedAt(LocalDateTime.now());
        doc.setUpdatedBy(AuthContext.get());
        HelpDoc saved = repository.save(doc);
        logService.record("帮助中心", "INFO", "帮助中心「" + saved.getTitle() + "」已保存");
        return new HelpDocView(saved.getDocKey(), saved.getTitle(), saved.getContent(),
                saved.getUpdatedAt().format(FULL), saved.getUpdatedBy());
    }

    @Transactional
    public HelpDocView reset(String key) {
        HelpDoc doc = doc(key);
        doc.setContent(doc.getDefaultContent());
        doc.setUpdatedAt(LocalDateTime.now());
        doc.setUpdatedBy(AuthContext.get());
        HelpDoc saved = repository.save(doc);
        logService.record("帮助中心", "INFO", "帮助中心「" + saved.getTitle() + "」已恢复默认内容");
        return new HelpDocView(saved.getDocKey(), saved.getTitle(), saved.getContent(),
                saved.getUpdatedAt().format(FULL), saved.getUpdatedBy());
    }

    public Map<String, String> titles() {
        Map<String, String> titles = new LinkedHashMap<>();
        titles.put("product", "产品说明");
        titles.put("manual", "使用说明");
        return titles;
    }

    private HelpDoc doc(String key) {
        String docKey = normalize(key);
        return repository.findByDocKey(docKey)
                .orElseThrow(() -> new BusinessException("帮助文档 " + docKey + " 不存在"));
    }

    private String normalize(String key) {
        if (key == null) {
            throw new BusinessException("帮助文档标识不能为空");
        }
        String docKey = key.trim().toLowerCase();
        if (!"product".equals(docKey) && !"manual".equals(docKey)) {
            throw new BusinessException("帮助文档标识仅支持 product / manual");
        }
        return docKey;
    }

    private String latestUpdatedAt(HelpDoc first, HelpDoc second) {
        LocalDateTime firstTime = first.getUpdatedAt();
        LocalDateTime secondTime = second.getUpdatedAt();
        if (firstTime == null && secondTime == null) {
            return null;
        }
        if (firstTime == null) {
            return secondTime.format(FULL);
        }
        if (secondTime == null) {
            return firstTime.format(FULL);
        }
        return (firstTime.isAfter(secondTime) ? firstTime : secondTime).format(FULL);
    }
}
