package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

/** Value object: rating delta (RR) and tier status returned by the rank calculator. */
public record RatingChange(int deltaRR, String tierStatus) {
    public RatingChange {
        if (tierStatus == null || tierStatus.isBlank()) {
            throw new DomainException("INVALID_TIER_STATUS", "Tier status is required");
        }
    }
}
