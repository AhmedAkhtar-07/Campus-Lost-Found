package com.lostfound.lostfound.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record PagedReports(
    List<ReportResponse> items,
    int page,
    int size,
    long totalItems,
    int totalPages
) {
    public static PagedReports from(Page<ReportResponse> page) {
        return new PagedReports(
            page.getContent(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages()
        );
    }
}
