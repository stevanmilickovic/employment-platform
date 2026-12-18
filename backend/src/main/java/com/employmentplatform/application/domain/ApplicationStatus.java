package com.employmentplatform.application.domain;

public enum ApplicationStatus {
    PENDING_CONFIRMATION,
    NEW,
    IN_REVIEW,
    NEEDS_INFORMATION,
    APPROVED,
    REJECTED;

    public boolean canChangeTo(ApplicationStatus next) {
        if (next == PENDING_CONFIRMATION || next == NEW || next == this) {
            return false;
        }
        return switch (this) {
            case PENDING_CONFIRMATION -> false;
            case NEW, IN_REVIEW, NEEDS_INFORMATION -> true;
            case APPROVED, REJECTED -> next == IN_REVIEW;
        };
    }
}
