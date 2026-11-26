package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import java.util.Objects;

/** Aggregate root: a recorded match result for a roster. Pure Java — no DB/HTTP annotations. */
public class Match {

    private final MatchId id;
    private final RosterId rosterId;
    private final String mapName;
    private final MatchScore score;
    private final PlayerPerformance performance;
    private final RatingChange ratingChange;

    public Match(MatchId id, RosterId rosterId, String mapName, MatchScore score,
                 PlayerPerformance performance, RatingChange ratingChange) {
        if (mapName == null || mapName.isBlank()) {
            throw new DomainException("INVALID_MAP_NAME", "Map name is required");
        }
        this.id = Objects.requireNonNull(id);
        this.rosterId = Objects.requireNonNull(rosterId);
        this.mapName = mapName.trim();
        this.score = Objects.requireNonNull(score);
        this.performance = Objects.requireNonNull(performance);
        this.ratingChange = Objects.requireNonNull(ratingChange);
    }

    public static Match record(RosterId rosterId, String mapName, MatchScore score,
                               PlayerPerformance performance, RatingChange ratingChange) {
        return new Match(MatchId.generate(), rosterId, mapName, score, performance, ratingChange);
    }

    public MatchId getId() { return id; }
    public RosterId getRosterId() { return rosterId; }
    public String getMapName() { return mapName; }
    public MatchScore getScore() { return score; }
    public MatchResult getResult() { return score.result(); }
    public PlayerPerformance getPerformance() { return performance; }
    public RatingChange getRatingChange() { return ratingChange; }
}
