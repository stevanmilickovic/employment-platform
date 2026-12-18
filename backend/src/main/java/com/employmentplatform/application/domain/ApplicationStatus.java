package com.employmentplatform.application.domain;

public enum ApplicationStatus {
    NEW,
    IN_REVIEW,
    NEEDS_INFORMATION,
    APPROVED,
    REJECTED;

    public boolean canChangeTo(ApplicationStatus next) {
        if (next == NEW || next == this) {
            return false;
        }
        return switch (this) {
            case NEW, IN_REVIEW, NEEDS_INFORMATION -> true;
            case APPROVED, REJECTED -> next == IN_REVIEW;
        };
    }
}
