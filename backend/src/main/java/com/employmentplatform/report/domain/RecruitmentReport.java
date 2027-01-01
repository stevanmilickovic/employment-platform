package com.employmentplatform.report.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class RecruitmentReport {
    private RecruitmentReport() {}

    public enum Metric { APPLICATIONS, APPROVED_CANDIDATES, SENT, REPLIES, WAITING, NO_CONTACT, CONFLICTS, HIRES }

    public record Filter(LocalDate from, LocalDate to, UUID agentId, UUID employerId, UUID positionId) {}

    public record Total(Metric id, long count, Filter filters) {}

    public record Entry(UUID id, String name, OffsetDateTime occurredAt) {}

    public record Page(List<Entry> content, boolean hasNext) {}
}
