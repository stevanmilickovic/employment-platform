package com.employmentplatform.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class AdminOrderTest {

    @Test
    void newestFirstUsesStableTieBreaker() {
        assertEquals(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")),
                AdminOrder.NEWEST.by("createdAt", "name"));
        assertEquals("submitted_at DESC, id", AdminOrder.NEWEST.sql("submitted_at", "name", "id"));
    }

    @Test
    void nameOrderingIsCaseInsensitiveInBothPersistencePaths() {
        assertEquals(Sort.by(Sort.Order.desc("name").ignoreCase(), Sort.Order.asc("id")),
                AdminOrder.NAME_DESC.by("createdAt", "name"));
        assertEquals("lower(name) DESC, id", AdminOrder.NAME_DESC.sql("submitted_at", "name", "id"));
    }
}
