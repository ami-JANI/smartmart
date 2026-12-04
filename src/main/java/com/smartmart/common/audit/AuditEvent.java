package com.smartmart.common.audit;

/**
 * Something worth keeping in the audit log (SCRUM-75): a login, a change to a
 * user or the shop settings, a return, a stock adjustment, a closed register
 * shift or an expense. Any module publishes it with Spring's
 * {@code ApplicationEventPublisher}; the auth module listens and stores it
 * (Observer pattern, GUIDELINES.md section 5.2), so no module depends on the
 * audit log itself.
 *
 * @param actor  who did it; null means the logged-in user
 * @param action what happened, for example {@code SALE_RETURNED}
 * @param detail one line saying what changed, for people reading the log
 */
public record AuditEvent(String actor, String action, String detail) {

    /** An action by the logged-in user. */
    public static AuditEvent of(String action, String detail) {
        return new AuditEvent(null, action, detail);
    }
}
