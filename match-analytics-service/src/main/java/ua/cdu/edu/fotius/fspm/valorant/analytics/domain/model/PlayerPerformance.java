package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import java.util.Objects;

/** Value object: a player's statistics in a single match. */
public record PlayerPerformance(PlayerId playerId, int kills, int deaths, int assists, int combatScore) {
    public PlayerPerformance {
        Objects.requireNonNull(playerId, "PlayerId cannot be null");
        if (kills < 0 || deaths < 0 || assists < 0 || combatScore < 0) {
            throw new DomainException("INVALID_MATCH_STATS", "Match statistics cannot be negative");
        }
    }
}
