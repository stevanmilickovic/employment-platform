package com.employmentplatform.listing.dto;

import java.util.List;

import org.springframework.data.domain.Page;

public record ListingPage<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> ListingPage<T> from(Page<T> page) {
        return new ListingPage<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
