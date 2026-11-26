package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/** Use-case failure; the REST layer maps {@link Reason} to an HTTP status. */
public class MatchSubmissionException extends RuntimeException {

    public enum Reason {
        ALREADY_SUBMITTED,
        ROSTER_NOT_LOCKED,
        ROSTER_NOT_FOUND,
        ROSTER_UNAVAILABLE,
        ARCHIVE_FAILED,
        PERSISTENCE_FAILED
    }

    private final Reason reason;

    public MatchSubmissionException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
