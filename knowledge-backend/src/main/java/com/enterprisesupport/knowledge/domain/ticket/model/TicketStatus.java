package com.enterprisesupport.knowledge.domain.ticket.model;
import java.util.Set;
public enum TicketStatus {
    OPEN, ASSIGNED, IN_PROGRESS, PENDING_CUSTOMER, RESOLVED, CLOSED, REOPENED;
    public boolean canTransitionTo(TicketStatus next) {
        if (next == null) return false;
        return switch (this) {
            case OPEN -> Set.of(ASSIGNED, IN_PROGRESS, CLOSED).contains(next);
            case ASSIGNED -> Set.of(IN_PROGRESS, PENDING_CUSTOMER, RESOLVED, OPEN).contains(next);
            case IN_PROGRESS -> Set.of(PENDING_CUSTOMER, RESOLVED, ASSIGNED).contains(next);
            case PENDING_CUSTOMER -> Set.of(IN_PROGRESS, RESOLVED, CLOSED).contains(next);
            case RESOLVED -> Set.of(CLOSED, REOPENED).contains(next);
            case CLOSED -> next == REOPENED;
            case REOPENED -> Set.of(ASSIGNED, IN_PROGRESS, RESOLVED).contains(next);
        };
    }
}
