package com.employmentplatform.employer.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record Contract(UUID id, UUID employerId, String employerName, UUID agentId, String agentEmail,
                       LocalDate sentDate, LocalDate dueDate, LocalDate returnedDate, String terms, boolean overdue) {
    public enum Status { OUTSTANDING, OVERDUE, RETURNED }

    public record Page(List<Contract> content, boolean hasNext) {}
}
