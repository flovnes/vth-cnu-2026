package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import io.micronaut.http.client.exceptions.HttpClientResponseException;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchSubmissionException.Reason;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.*;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

import java.util.List;

@Singleton
public class MatchApplicationService {

    private static final Logger log = LoggerFactory.getLogger(MatchApplicationService.class);

    private final MatchRepository matchRepository;
    private final RankCalculatorClient rankClient;
    private final RosterServiceClient rosterClient;

    @Inject
    public MatchApplicationService(MatchRepository matchRepository,
                                   RankCalculatorClient rankClient,
                                   RosterServiceClient rosterClient) {
        this.matchRepository = matchRepository;
        this.rankClient = rankClient;
        this.rosterClient = rosterClient;
    }

    /**
     * Use case "MatchSubmitted": verify roster is LOCKED -> calculate RR -> archive roster -> persist match.
     * If persistence fails, the roster archive is compensated (unarchive).
     */
    public Match submitMatch(SubmitMatchCommand cmd, String authHeader) {
        // 1. Domain validation (fail fast, before any remote call)
        RosterId rosterId = new RosterId(cmd.rosterId());
        MatchScore score = new MatchScore(MatchResult.of(cmd.isWin()), cmd.roundMargin());
        PlayerPerformance performance = new PlayerPerformance(
            new PlayerId(cmd.playerId()), cmd.kills(), cmd.deaths(), cmd.assists(), cmd.combatScore());

        // 2. Roster must be LOCKED
        ensureRosterLocked(rosterId, authHeader);

        // 3. Calculate rating
        var rankRes = rankClient.calculateRating(new RankCalculatorClient.RankCalculationRequest(
            cmd.isWin(), cmd.roundMargin(), cmd.kills(), cmd.deaths(), cmd.assists(), cmd.combatScore(), cmd.isAfk()));
        log.info("submitMatch - rank calc: deltaRR={}, tierStatus={}", rankRes.deltaRR(), rankRes.tierStatus());

        Match match = Match.record(rosterId, cmd.mapName(), score, performance,
            new RatingChange(rankRes.deltaRR(), rankRes.tierStatus()));

        // 4. Archive roster FIRST (outside DB transaction) — if it fails, nothing is persisted
        archiveRoster(rosterId, authHeader);

        // 5. Persist match; compensate on failure
        try {
            matchRepository.save(match);
        } catch (Exception e) {
            compensateArchive(rosterId, authHeader);
            throw new MatchSubmissionException(Reason.PERSISTENCE_FAILED, "Failed to persist match: " + e.getMessage());
        }

        log.info("submitMatch - match recorded: matchId={}", match.getId().value());
        return match;
    }

    public List<MatchHistoryEntry> getMatchHistory(PlayerId playerId) {
        return matchRepository.findHistoryByPlayer(playerId);
    }

    private void ensureRosterLocked(RosterId rosterId, String authHeader) {
        String id = rosterId.value();
        String status;
        try {
            status = rosterClient.getRoster(id, authHeader).status();
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 404) {
                throw new MatchSubmissionException(Reason.ROSTER_NOT_FOUND, "Roster not found for roster " + id);
            }
            throw new MatchSubmissionException(Reason.ROSTER_UNAVAILABLE,
                "Could not verify roster status for roster " + id + ": " + e.getMessage());
        } catch (Exception e) {
            throw new MatchSubmissionException(Reason.ROSTER_UNAVAILABLE,
                "Could not verify roster status for roster " + id + ": " + e.getMessage());
        }

        if ("ARCHIVED".equals(status)) {
            log.warn("submitMatch - roster {} is ARCHIVED (already submitted), rejecting", id);
            throw new MatchSubmissionException(Reason.ALREADY_SUBMITTED, "Match already submitted for roster " + id);
        }
        if (!"LOCKED".equals(status)) {
            log.warn("submitMatch - roster {} is {} (not LOCKED), rejecting", id, status);
            throw new MatchSubmissionException(Reason.ROSTER_NOT_LOCKED,
                "Roster must be LOCKED before match submission (current status: " + status + ")");
        }
    }

    private void archiveRoster(RosterId rosterId, String authHeader) {
        String id = rosterId.value();
        try {
            rosterClient.archiveRoster(id, authHeader);
            log.info("submitMatch - roster {} archived", id);
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 409) {
                log.warn("submitMatch - roster {} already archived (409)", id);
                throw new MatchSubmissionException(Reason.ALREADY_SUBMITTED, "Match already submitted for roster " + id);
            }
            throw new MatchSubmissionException(Reason.ARCHIVE_FAILED,
                "Failed to archive roster " + id + ": " + e.getMessage());
        } catch (Exception e) {
            throw new MatchSubmissionException(Reason.ARCHIVE_FAILED,
                "Failed to archive roster " + id + ": " + e.getMessage());
        }
    }

    private void compensateArchive(RosterId rosterId, String authHeader) {
        try {
            rosterClient.unarchiveRoster(rosterId.value(), authHeader);
            log.info("submitMatch - compensated: roster {} unarchived", rosterId.value());
        } catch (Exception e) {
            log.warn("submitMatch - compensation failed for roster {}: {}", rosterId.value(), e.getMessage());
        }
    }
}
