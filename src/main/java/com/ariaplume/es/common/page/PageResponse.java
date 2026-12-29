package com.ariaplume.es.common.page;

import java.util.List;

public class PageResponse<T> {

    private List<T> records;
    private Integer page;
    private Integer pageSize;
    private Long total;

    public PageResponse() {
    }

    public PageResponse(List<T> records, Integer page, Integer pageSize, Long total) {
        this.records = records;
        this.page = page;
        this.pageSize = pageSize;
        this.total = total;
    }

    public List<T> getRecords() {
        return records;
    }

    public Integer getPage() {
        return page;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public Long getTotal() {
        return total;
    }
}