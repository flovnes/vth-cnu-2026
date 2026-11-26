package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import java.util.Objects;

/** Value object: match outcome + round margin (regulation match: 1..13 rounds). */
public record MatchScore(MatchResult result, int roundMargin) {
    public static final int MIN_MARGIN = 1;
    public static final int MAX_MARGIN = 13;

    public MatchScore {
        Objects.requireNonNull(result, "MatchResult cannot be null");
        if (roundMargin < MIN_MARGIN || roundMargin > MAX_MARGIN) {
            throw new DomainException("INVALID_ROUND_MARGIN",
                "roundMargin must be between " + MIN_MARGIN + " and " + MAX_MARGIN);
        }
    }
}
