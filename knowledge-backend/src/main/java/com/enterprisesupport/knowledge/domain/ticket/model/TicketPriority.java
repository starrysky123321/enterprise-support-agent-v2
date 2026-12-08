package com.enterprisesupport.knowledge.domain.ticket.model;
public enum TicketPriority {
    P0_CRITICAL(2), P1_HIGH(8), P2_MEDIUM(24), P3_LOW(72);
    private final int slaHours;
    TicketPriority(int slaHours) { this.slaHours = slaHours; }
    public int slaHours() { return slaHours; }
}
