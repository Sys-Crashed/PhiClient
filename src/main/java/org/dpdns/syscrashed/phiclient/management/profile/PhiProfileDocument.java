package org.dpdns.syscrashed.phiclient.management.profile;

import java.util.Objects;

/**
 * One decoded Profile manifest and semantic snapshot (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 */
public final class PhiProfileDocument {

    private final PhiProfileManifest manifest;
    private final PhiProfileSnapshot snapshot;

    /**
     * @param manifest public manifest and checksum.
     * @param snapshot semantic configuration payload.
     */
    public PhiProfileDocument(PhiProfileManifest manifest, PhiProfileSnapshot snapshot) {
        if (manifest == null || snapshot == null) {
            throw new IllegalArgumentException("Profile document parts must not be null.");
        }
        this.manifest = manifest;
        this.snapshot = snapshot;
    }

    /** @return the public manifest. */
    public PhiProfileManifest getManifest() {
        return this.manifest;
    }

    /** @return the semantic snapshot. */
    public PhiProfileSnapshot getSnapshot() {
        return this.snapshot;
    }

    /**
     * @param manifest replacement manifest.
     * @return a document with the same snapshot.
     */
    public PhiProfileDocument withManifest(PhiProfileManifest manifest) {
        return new PhiProfileDocument(manifest, this.snapshot);
    }

    /**
     * @param snapshot replacement snapshot.
     * @return a document with the same manifest.
     */
    public PhiProfileDocument withSnapshot(PhiProfileSnapshot snapshot) {
        return new PhiProfileDocument(this.manifest, snapshot);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiProfileDocument)) {
            return false;
        }
        PhiProfileDocument document = (PhiProfileDocument) other;
        return this.manifest.equals(document.manifest)
                && this.snapshot.equals(document.snapshot);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.manifest, this.snapshot);
    }
}
