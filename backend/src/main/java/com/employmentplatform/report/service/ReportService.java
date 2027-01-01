package com.employmentplatform.report.service;

import java.util.Arrays;
import java.util.List;

import com.employmentplatform.report.domain.RecruitmentReport.Filter;
import com.employmentplatform.report.domain.RecruitmentReport.Metric;
import com.employmentplatform.report.domain.RecruitmentReport.Page;
import com.employmentplatform.report.domain.RecruitmentReport.Total;
import com.employmentplatform.report.repository.ReportRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ReportService {
    private final ReportRepository reports;

    public ReportService(ReportRepository reports) {
        this.reports = reports;
    }

    public List<Total> totals(Filter filter) {
        validate(filter);
        var counts = reports.counts(filter);
        return Arrays.stream(Metric.values()).map(metric -> new Total(metric, counts.getOrDefault(metric, 0L), filter)).toList();
    }

    public Page entries(Filter filter, Metric metric, int page, int size) {
        validate(filter);
        var entries = reports.entries(filter, metric, size + 1, (long) page * size);
        return new Page(entries.stream().limit(size).toList(), entries.size() > size);
    }

    private static void validate(Filter filter) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid report period");
        }
    }
}
