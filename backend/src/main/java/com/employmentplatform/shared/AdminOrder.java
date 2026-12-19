package com.employmentplatform.shared;

import org.springframework.data.domain.Sort;

public enum AdminOrder {
    NEWEST, OLDEST, NAME_ASC, NAME_DESC;

    public Sort by(String timestamp, String name) {
        Sort.Order primary = switch (this) {
            case NEWEST -> Sort.Order.desc(timestamp);
            case OLDEST -> Sort.Order.asc(timestamp);
            case NAME_ASC -> Sort.Order.asc(name).ignoreCase();
            case NAME_DESC -> Sort.Order.desc(name).ignoreCase();
        };
        return Sort.by(primary, Sort.Order.asc("id"));
    }

    // Only repository-owned column names reach this SQL fragment.
    public String sql(String timestamp, String name, String id) {
        String primary = switch (this) {
            case NEWEST -> timestamp + " DESC";
            case OLDEST -> timestamp + " ASC";
            case NAME_ASC -> "lower(" + name + ") ASC";
            case NAME_DESC -> "lower(" + name + ") DESC";
        };
        return primary + ", " + id;
    }
}
