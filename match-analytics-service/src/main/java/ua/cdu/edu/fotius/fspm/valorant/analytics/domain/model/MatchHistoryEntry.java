package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

/** Read model: one row of a player's match history. */
public record MatchHistoryEntry(MatchId matchId, String mapName, MatchResult result, int deltaRR, String tierStatus) {}
