package com.demodulator.common;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * 统一分页返回体：{"list":[...],"total":0,"page":1,"size":10}
 */
public class PageResult<T> {

    public final List<T> list;
    public final long total;
    public final int page;
    public final int size;

    public PageResult(List<T> list, long total, int page, int size) {
        this.list = list;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<T> list() {
        return list;
    }

    public long total() {
        return total;
    }

    public int page() {
        return page;
    }

    public int size() {
        return size;
    }

    public static <T> PageResult<T> of(Page<T> page) {
        return new PageResult<>(page.getContent(), page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    public static <T> PageResult<T> of(List<T> list, long total, int page, int size) {
        return new PageResult<>(list, total, page, size);
    }
}
