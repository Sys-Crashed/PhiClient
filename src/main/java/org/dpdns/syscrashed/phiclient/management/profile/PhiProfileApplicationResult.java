package org.dpdns.syscrashed.phiclient.management.profile;

/**
 * Result of one transactional Profile apply (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 */
public final class PhiProfileApplicationResult {

    private final boolean success;
    private final boolean rollbackFailed;
    private final PhiProfileError error;
    private final int applied;
    private final int ignored;
    private final int preserved;
    private final int defaulted;

    private PhiProfileApplicationResult(boolean success, boolean rollbackFailed,
                                        PhiProfileError error, int applied, int ignored,
                                        int preserved, int defaulted) {
        this.success = success;
        this.rollbackFailed = rollbackFailed;
        this.error = error;
        this.applied = applied;
        this.ignored = ignored;
        this.preserved = preserved;
        this.defaulted = defaulted;
    }

    /**
     * @param plan the applied plan.
     * @return a successful result.
     */
    public static PhiProfileApplicationResult success(PhiProfilePlan plan) {
        int ignoredCount = plan != null ? plan.getIgnored().size() : 0;
        int preservedCount = plan != null ? plan.getPreserved().size() : 0;
        return new PhiProfileApplicationResult(true, false, null,
                plan != null ? plan.getDiff().getEntries().size() : 0,
                ignoredCount, preservedCount, countDefaults(plan));
    }

    /**
     * @param error          stable failure.
     * @param rollbackFailed whether restoring the before state failed.
     * @return a failed result.
     */
    public static PhiProfileApplicationResult failure(PhiProfileError error,
                                                       boolean rollbackFailed) {
        return new PhiProfileApplicationResult(false, rollbackFailed,
                error != null ? error : PhiProfileError.WRITE_FAILED,
                0, 0, 0, 0);
    }

    /** @return true when every runtime and persistence step succeeded. */
    public boolean isSuccess() {
        return this.success;
    }

    /** @return true when compensation could not restore the before state. */
    public boolean isRollbackFailed() {
        return this.rollbackFailed;
    }

    /** @return stable failure, or {@code null}. */
    public PhiProfileError getError() {
        return this.error;
    }

    /** @return number of changed semantic values. */
    public int getAppliedCount() {
        return this.applied;
    }

    /** @return number of ignored unknown items. */
    public int getIgnoredCount() {
        return this.ignored;
    }

    /** @return number of local modules preserved. */
    public int getPreservedCount() {
        return this.preserved;
    }

    /** @return number of defaulted missing fields. */
    public int getDefaultedCount() {
        return this.defaulted;
    }

    private static int countDefaults(PhiProfilePlan plan) {
        if (plan == null) {
            return 0;
        }
        int count = 0;
        for (String note : plan.getNotes()) {
            if (note.startsWith("default_")) {
                count++;
            }
        }
        return count;
    }
}
