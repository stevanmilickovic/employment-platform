package com.employmentplatform.report.controller;

import java.util.List;

import com.employmentplatform.report.domain.RecruitmentReport.Filter;
import com.employmentplatform.report.domain.RecruitmentReport.Metric;
import com.employmentplatform.report.domain.RecruitmentReport.Page;
import com.employmentplatform.report.domain.RecruitmentReport.Total;
import com.employmentplatform.report.service.ReportService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
public class ReportResource {
    private final ReportService reports;

    public ReportResource(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping
    public List<Total> totals(@ModelAttribute Filter filter) {
        return reports.totals(filter);
    }

    @GetMapping("/{metric}")
    public Page entries(@ModelAttribute Filter filter, @PathVariable Metric metric,
                        @RequestParam(defaultValue = "0") @Min(0) int page,
                        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return reports.entries(filter, metric, page, size);
    }
}
