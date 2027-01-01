package com.employmentplatform.report.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.employmentplatform.report.domain.RecruitmentReport.Entry;
import com.employmentplatform.report.domain.RecruitmentReport.Filter;
import com.employmentplatform.report.domain.RecruitmentReport.Metric;
import com.employmentplatform.report.repository.ReportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportServiceTest {
    private final ReportRepository reports = mock(ReportRepository.class);
    private final ReportService service = new ReportService(reports);

    @Test
    void rejectsReversedDatesBeforeReadingRecords() {
        LocalDate today = LocalDate.of(2027, 1, 1);
        var filter = new Filter(today, today.minusDays(1), null, null, null);
        assertThatThrownBy(() -> service.totals(filter)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(reports);
    }

    @Test
    void includesZeroTotalsAndKeepsFiltersWhenPaging() {
        var filter = new Filter(null, null, UUID.randomUUID(), null, null);
        when(reports.counts(filter)).thenReturn(Map.of(Metric.SENT, 3L));
        assertThat(service.totals(filter)).hasSize(Metric.values().length)
                .allSatisfy(total -> assertThat(total.count()).isEqualTo(total.id() == Metric.SENT ? 3L : 0L));
        var first = new Entry(UUID.randomUUID(), "One", OffsetDateTime.now());
        var next = new Entry(UUID.randomUUID(), "Two", OffsetDateTime.now());
        when(reports.entries(filter, Metric.SENT, 2, 1L)).thenReturn(List.of(first, next));
        var page = service.entries(filter, Metric.SENT, 1, 1);
        assertThat(page.content()).containsExactly(first);
        assertThat(page.hasNext()).isTrue();
    }
}
