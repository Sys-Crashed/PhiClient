package org.dpdns.syscrashed.phiclient.management.profile;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable resolved plan for applying a local or imported Profile (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 */
public final class PhiProfilePlan {

    private final boolean importOperation;
    private final File sourceFile;
    private final PhiProfileDocument document;
    private final PhiProfileSnapshot base;
    private final PhiProfileSnapshot candidate;
    private final PhiProfileDiff diff;
    private final List<String> ignored;
    private final List<String> preserved;
    private final List<String> notes;

    /**
     * @param importOperation whether the plan originated from an external file.
     * @param sourceFile      external source file, or {@code null} for a local Profile.
     * @param document        source document.
     * @param base            complete live snapshot captured when planning started.
     * @param candidate       resolved complete snapshot to apply.
     * @param diff            semantic before/after diff.
     * @param ignored         ignored unknown Profile items.
     * @param preserved       local modules not present in the Profile.
     * @param notes           defaulted or otherwise adjusted fields from codec validation.
     */
    public PhiProfilePlan(boolean importOperation, File sourceFile,
                          PhiProfileDocument document, PhiProfileSnapshot base,
                          PhiProfileSnapshot candidate,
                          PhiProfileDiff diff, List<String> ignored,
                          List<String> preserved, List<String> notes) {
        if (document == null || base == null || candidate == null || diff == null) {
            throw new IllegalArgumentException("Profile plan parts must not be null.");
        }
        this.importOperation = importOperation;
        this.sourceFile = sourceFile;
        this.document = document;
        this.base = base;
        this.candidate = candidate;
        this.diff = diff;
        this.ignored = copy(ignored);
        this.preserved = copy(preserved);
        this.notes = copy(notes);
    }

    /** @return true for an external file import. */
    public boolean isImportOperation() {
        return this.importOperation;
    }

    /** @return external source file, or {@code null}. */
    public File getSourceFile() {
        return this.sourceFile;
    }

    /** @return source document. */
    public PhiProfileDocument getDocument() {
        return this.document;
    }

    /** @return complete live snapshot captured when planning started. */
    public PhiProfileSnapshot getBase() {
        return this.base;
    }

    /** @return resolved complete snapshot that will be applied. */
    public PhiProfileSnapshot getCandidate() {
        return this.candidate;
    }

    /** @return semantic diff. */
    public PhiProfileDiff getDiff() {
        return this.diff;
    }

    /** @return ignored unknown Profile item ids. */
    public List<String> getIgnored() {
        return this.ignored;
    }

    /** @return local module ids preserved because the Profile omitted them. */
    public List<String> getPreserved() {
        return this.preserved;
    }

    /** @return codec adjustment notes. */
    public List<String> getNotes() {
        return this.notes;
    }

    private static List<String> copy(List<String> values) {
        return values == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(values));
    }
}
