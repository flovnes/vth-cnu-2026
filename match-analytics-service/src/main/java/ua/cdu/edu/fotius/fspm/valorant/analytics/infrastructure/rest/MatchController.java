package ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.rest;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Error;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Inject;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchApplicationService;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchSubmissionException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.SubmitMatchCommand;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;

/** REST adapter: HTTP handling, auth check, DTO mapping, delegation to MatchApplicationService. */
@Controller("/api/v1/matches")
public class MatchController {

    private static final Logger log = LoggerFactory.getLogger(MatchController.class);

    private final MatchApplicationService matchService;

    @Inject
    public MatchController(MatchApplicationService matchService) {
        this.matchService = matchService;
    }

    @Serdeable public record MatchSubmissionRequest(String rosterId, String playerId, String mapName, boolean isWin, int roundMargin, int kills, int deaths, int assists, int combatScore, boolean isAfk) {}
    @Serdeable public record MatchSubmissionResponse(String matchId, int deltaRR, String tierStatus) {}
    @Serdeable public record MatchHistoryItemDto(String matchId, String mapName, String result, int deltaRR, String tierStatus) {}
    @Serdeable public record ErrorDto(String code, String message) {}

    @ExecuteOn(TaskExecutors.BLOCKING)
    @Post("/submit")
    public MatchSubmissionResponse submitMatch(@Body MatchSubmissionRequest request,
                                               @Header("Authorization") Optional<String> authHeader) {
        log.info("POST /matches/submit - rosterId={}, playerId={}, map={}, isWin={}",
            request.rosterId(), request.playerId(), request.mapName(), request.isWin());

        String token = authHeader
            .filter(h -> !h.isBlank() && h.startsWith("Bearer "))
            .orElseThrow(() -> new HttpStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid Bearer token"));

        Match match = matchService.submitMatch(toCommand(request), token);
        return new MatchSubmissionResponse(
            match.getId().value(),
            match.getRatingChange().deltaRR(),
            match.getRatingChange().tierStatus());
    }

    @Get("/history/{playerId}")
    public HttpResponse<List<MatchHistoryItemDto>> getMatchHistory(String playerId) {
        log.info("GET /matches/history/{}", playerId);
        List<MatchHistoryItemDto> history = matchService.getMatchHistory(new PlayerId(playerId)).stream()
            .map(e -> new MatchHistoryItemDto(e.matchId().value(), e.mapName(), e.result().name(), e.deltaRR(), e.tierStatus()))
            .toList();
        return HttpResponse.ok(history);
    }

    @Error(exception = MatchSubmissionException.class)
    public HttpResponse<ErrorDto> handleSubmissionError(HttpRequest<?> request, MatchSubmissionException ex) {
        HttpStatus status = switch (ex.getReason()) {
            case ALREADY_SUBMITTED -> HttpStatus.CONFLICT;
            case PERSISTENCE_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            case ROSTER_NOT_LOCKED, ROSTER_NOT_FOUND, ROSTER_UNAVAILABLE, ARCHIVE_FAILED -> HttpStatus.BAD_REQUEST;
        };
        log.warn("Match submission rejected ({}): {}", ex.getReason(), ex.getMessage());
        return HttpResponse.status(status).body(new ErrorDto(ex.getReason().name(), ex.getMessage()));
    }

    @Error(exception = DomainException.class)
    public HttpResponse<ErrorDto> handleDomainError(HttpRequest<?> request, DomainException ex) {
        log.warn("Domain error: {} - {}", ex.getCode(), ex.getMessage());
        return HttpResponse.badRequest(new ErrorDto(ex.getCode(), ex.getMessage()));
    }

    private SubmitMatchCommand toCommand(MatchSubmissionRequest r) {
        return new SubmitMatchCommand(r.rosterId(), r.playerId(), r.mapName(), r.isWin(), r.roundMargin(),
            r.kills(), r.deaths(), r.assists(), r.combatScore(), r.isAfk());
    }
}
