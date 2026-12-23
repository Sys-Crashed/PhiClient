package org.dpdns.syscrashed.phiclient.management.title;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.platform.PhiFileDialogResult;
import org.dpdns.syscrashed.phiclient.platform.UrlOpener;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

/**
 * The background library of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.management.title}).
 *
 * <p>This is the single owner of the title-screen background selection: it scans the
 * {@code <game dir>/PhiClient/backgrounds/} folder, remembers the current selection in
 * {@code <game dir>/PhiClient/title.properties}, and offers the two file operations of the picker -
 * importing images through the system dialog and opening the folder in the file manager. The built-in
 * artwork is always the first entry and never references a file on disk.</p>
 *
 * <p>The file dialog is reached through reflection (like {@code PhiMusicImporter}), so the client does
 * not need AWT on the class path: on a platform without it the dialog degrades to a warning and zero
 * imports. The dialog is modal and blocks the caller, so {@link #importViaDialog()} must run on the
 * client thread.</p>
 */
public final class PhiTitleBackgroundLibrary {

    /** The key that identifies the built-in artwork in the config and in the entry list. */
    public static final String BUILTIN = "builtin";

    /** The config file name inside the client folder. */
    private static final String CONFIG_FILE = "title.properties";

    /** The config key of the selected background. */
    private static final String KEY_BACKGROUND = "background";

    /** The file extensions accepted as a background image (matched case-insensitively). */
    private static final String[] EXTENSIONS = { ".png", ".jpg", ".jpeg", ".bmp", ".gif" };

    /**
     * The interval between two folder checks in milliseconds. The picker follows images that are
     * deleted, added or replaced in the file manager, so the check has to be quick on the one hand
     * but must not stat the folder every frame on the other.
     */
    private static final long POLL_INTERVAL_MS = 400L;

    /** The folder the images are copied into. */
    private final File backgroundsDir;

    /** The config file that remembers the current selection. */
    private final File configFile;

    /** The scanned entries in display order (built-in first, then files by name). */
    private final List<Entry> entries = new ArrayList<Entry>();

    /**
     * The unmodifiable view handed out by {@link #entries()}. It is created once and follows the
     * backing list, so a frame never allocates a wrapper.
     */
    private final List<Entry> entryView = Collections.unmodifiableList(this.entries);

    /** The currently selected entry (never null after {@link #load()}). */
    private Entry currentEntry;

    /**
     * The state of the folder at the last scan: absolute path to version stamp of every image. The
     * picker compares a fresh snapshot against it to notice images that were deleted, added or
     * replaced outside of the client. A snapshot is kept instead of re-reading the files, because
     * a replaced file already reports its new stamp when it is queried.
     */
    private final Map<String, String> folderState = new HashMap<String, String>();

    /** The time of the last folder check in milliseconds. */
    private long lastPollAt;

    /** Single background scanner used by {@link #poll()}. */
    private final ExecutorService scanExecutor = Executors.newSingleThreadExecutor(
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "PhiTitleBackgroundScan");
                    thread.setDaemon(true);
                    return thread;
                }
            });

    /** Snapshot job currently running on {@link #scanExecutor}, or {@code null}. */
    private Future<Map<String, String>> pendingScan;

    private boolean shutdown;

    public PhiTitleBackgroundLibrary() {
        this(PhiPaths.backgroundsDir(), PhiPaths.configFile(CONFIG_FILE));
    }

    /**
     * Creates a library for explicit directories, primarily for isolated validation.
     *
     * @param backgroundsDir the directory containing user background images.
     * @param configFile     the persisted selection file.
     */
    public PhiTitleBackgroundLibrary(File backgroundsDir, File configFile) {
        if (backgroundsDir == null || configFile == null) {
            throw new IllegalArgumentException("Background library files must not be null.");
        }
        this.backgroundsDir = backgroundsDir.getAbsoluteFile();
        this.configFile = configFile.getAbsoluteFile();
    }

    /** Stops the background scanner. Safe to call more than once. */
    public void shutdown() {
        if (this.shutdown) {
            return;
        }
        this.shutdown = true;
        this.pendingScan = null;
        this.scanExecutor.shutdownNow();
    }

    /**
     * Reads the persisted selection and scans the folder. Missing or broken files fall back to the
     * built-in artwork.
     */
    public void load() {
        String persisted = readPersisted();

        this.currentEntry = null;
        rescan();

        Entry found = find(persisted);

        if (found != null) {
            this.currentEntry = found;
            return;
        }

        this.currentEntry = builtinEntry();

        if (!BUILTIN.equals(persisted)) {
            // The persisted image was deleted while the client was closed: fall back for good.
            PhiLogger.warn("PhiTitleBackgroundLibrary - the selected background " + persisted
                    + " does not exist anymore, using the built-in artwork");
            writePersisted(BUILTIN);
        }
    }

    /**
     * @return the scanned entries in display order (an unmodifiable view that follows rescans).
     */
    public List<Entry> entries() {
        return this.entryView;
    }

    /**
     * @return the currently selected entry (falls back to the built-in artwork).
     */
    public Entry current() {
        if (this.currentEntry == null) {
            this.currentEntry = builtinEntry();
        }

        return this.currentEntry;
    }

    /**
     * Switches the selection to the given entry and persists it.
     *
     * @param entry the entry to select (must be one of {@link #entries()}).
     * @return true when the selection changed.
     */
    public boolean select(Entry entry) {
        if (entry == null || !this.entries.contains(entry)) {
            return false;
        }

        this.currentEntry = entry;
        writePersisted(entry.key());
        return true;
    }

    /**
     * Re-scans the folder and rebuilds the entry list, keeping the current selection when it still
     * exists.
     */
    public void rescan() {
        applySnapshot(scanFolder());
    }

    /**
     * Checks the folder for changes made outside of the client - an image deleted, added or
     * replaced in the file manager - and rebuilds the entry list when something changed. The check
     * is throttled to {@link #POLL_INTERVAL_MS} and only compares a snapshot of the folder, so it
     * costs one directory listing per interval and never touches the disk per frame.
     *
     * <p>When the selected image disappeared, the selection falls back to the built-in artwork and
     * the fallback is persisted, so the picker and the backdrop agree again.</p>
     *
     * @return the image files that disappeared or changed on disk (empty when nothing changed).
     */
    public List<File> poll() {
        long now = System.currentTimeMillis();

        if (this.shutdown || now - this.lastPollAt < POLL_INTERVAL_MS) {
            return Collections.emptyList();
        }

        if (this.pendingScan == null) {
            this.lastPollAt = now;
            try {
                this.pendingScan = this.scanExecutor.submit(
                        new Callable<Map<String, String>>() {
                            @Override
                            public Map<String, String> call() {
                                return scanFolder();
                            }
                        });
            } catch (RejectedExecutionException ignored) {
                return Collections.emptyList();
            }
            return Collections.emptyList();
        }
        if (!this.pendingScan.isDone()) {
            return Collections.emptyList();
        }

        Map<String, String> latest;
        try {
            latest = this.pendingScan.get();
        } catch (Exception exception) {
            this.pendingScan = null;
            PhiLogger.warn("PhiTitleBackgroundLibrary - background scan failed");
            return Collections.emptyList();
        }
        this.pendingScan = null;

        if (latest.equals(this.folderState)) {
            return Collections.emptyList();
        }

        Map<String, String> before = new HashMap<String, String>(this.folderState);
        String selectedBefore = current().key();
        applySnapshot(latest);

        if (!selectedBefore.equals(current().key())) {
            writePersisted(current().key());
            PhiLogger.warn("PhiTitleBackgroundLibrary - the selected background " + selectedBefore
                    + " was removed outside of the client, using the built-in artwork");
        }

        return changedFiles(before);
    }

    /**
     * @param before the state of the folder before the rescan.
     * @return the files whose image disappeared or changed on disk.
     */
    private List<File> changedFiles(Map<String, String> before) {
        List<File> changed = new ArrayList<File>();

        for (Map.Entry<String, String> entry : this.folderState.entrySet()) {
            String previous = before.get(entry.getKey());

            if (previous == null || !previous.equals(entry.getValue())) {
                // New, or replaced by a different image under the same path.
                changed.add(new File(entry.getKey()));
            }
        }

        for (String path : before.keySet()) {
            if (!this.folderState.containsKey(path)) {
                // Deleted outside of the client. The file is gone, so a path is all that is known.
                changed.add(new File(path));
            }
        }

        return changed;
    }

    /**
     * @return the absolute path and version stamp of every image of the folder.
     */
    private Map<String, String> scanFolder() {
        Map<String, String> files = new HashMap<String, String>();
        File[] children = this.backgroundsDir.isDirectory() ? this.backgroundsDir.listFiles() : null;

        if (children == null) {
            return files;
        }

        for (File child : children) {
            if (child.isFile() && hasSupportedExtension(child)) {
                files.put(child.getAbsolutePath(), stampOf(child));
            }
        }

        return files;
    }

    /**
     * @return the version stamp of an image file ({@code length|lastModified}).
     */
    private static String stampOf(File file) {
        return file.length() + "|" + file.lastModified();
    }

    private void applySnapshot(Map<String, String> snapshot) {
        List<File> files = new ArrayList<File>();
        for (String path : snapshot.keySet()) {
            files.add(new File(path));
        }
        rebuild(files);
        this.folderState.clear();
        this.folderState.putAll(snapshot);
    }

    private void rebuild(List<File> files) {
        String selectedKey = this.currentEntry == null ? BUILTIN : this.currentEntry.key();

        this.entries.clear();
        this.entries.add(new Entry(true, BUILTIN, null));

        Collections.sort(files, new Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                return left.getName().compareToIgnoreCase(right.getName());
            }
        });

        for (File file : files) {
            this.entries.add(new Entry(false, file.getName(), file));
        }

        // The scan rebuilds the entries, so the selection is re-attached by key; a selection whose
        // image is gone falls back to the built-in artwork.
        Entry found = find(selectedKey);
        this.currentEntry = found != null ? found : builtinEntry();
    }

    /**
     * Deletes the image of an entry on disk and rebuilds the list. The built-in artwork cannot be
     * deleted. When the deleted image was the selected one, the selection falls back to the built-in
     * artwork and the fallback is persisted.
     *
     * @param entry the entry to delete.
     * @return true when the file was deleted.
     */
    public boolean delete(Entry entry) {
        if (entry == null || entry.isBuiltin() || entry.file() == null) {
            return false;
        }

        String selectedBefore = current().key();
        String deletedName = entry.name();

        try {
            if (!Files.deleteIfExists(entry.file().toPath())) {
                PhiLogger.warn("PhiTitleBackgroundLibrary - cannot delete " + deletedName
                        + " (it does not exist anymore)");
                rescan();
                return false;
            }
        } catch (IOException e) {
            PhiLogger.warn("PhiTitleBackgroundLibrary - cannot delete " + deletedName);
            return false;
        } catch (SecurityException e) {
            PhiLogger.warn("PhiTitleBackgroundLibrary - cannot delete " + deletedName);
            return false;
        }

        rescan();

        if (!selectedBefore.equals(current().key())) {
            writePersisted(current().key());
        }

        PhiLogger.info("PhiTitleBackgroundLibrary - deleted " + deletedName);
        return true;
    }

    /**
     * Resets the selection to the built-in artwork after the active image disappeared or broke, and
     * persists the fallback. The list is rebuilt, so the missing file leaves the picker as well.
     *
     * @return true when the selection actually changed.
     */
    public boolean fallBackToBuiltin() {
        if (this.currentEntry != null && this.currentEntry.isBuiltin()) {
            return false;
        }

        rescan();
        this.currentEntry = builtinEntry();
        writePersisted(BUILTIN);
        return true;
    }

    /**
     * @param key the entry key.
     * @return the entry with that key, or {@code null} when it is not in the list.
     */
    private Entry find(String key) {
        if (key == null) {
            return null;
        }

        for (Entry entry : this.entries) {
            if (entry.key().equals(key)) {
                return entry;
            }
        }

        return null;
    }

    /**
     * Opens the system file dialog (multi-select) and copies the picked images into the background
     * folder. Blocks until the dialog closes. Must run on the client thread.
     *
     * @return the number of imported images (0 when cancelled or unavailable).
     */
    public int importViaDialog() {
        try {
            Class<?> dialogClass = Class.forName("java.awt.FileDialog");
            Class<?> frameClass = Class.forName("java.awt.Frame");
            Constructor<?> constructor = dialogClass.getConstructor(frameClass, String.class);
            Object dialog = constructor.newInstance(null, "Import background");
            dialogClass.getMethod("setMultipleMode", boolean.class).invoke(dialog, true);
            dialogClass.getMethod("setVisible", boolean.class).invoke(dialog, true);

            List<File> picked = new ArrayList<File>();
            Object files = dialogClass.getMethod("getFiles").invoke(dialog);

            if (files instanceof File[]) {
                for (File file : (File[]) files) {
                    if (file != null) {
                        picked.add(file);
                    }
                }
            }

            if (picked.isEmpty()) {
                // Older JDKs only expose the single file.
                File single = PhiFileDialogResult.singleFile(dialog);
                if (single != null) {
                    picked.add(single);
                }
            }

            if (picked.isEmpty()) {
                return 0;
            }

            int imported = copyIntoLibrary(picked);

            if (imported > 0) {
                rescan();
            }

            return imported;
        } catch (Throwable t) {
            PhiLogger.warn("PhiTitleBackgroundLibrary - the file dialog is not available on this platform");
            return 0;
        }
    }

    /**
     * Opens the background folder in the system file manager.
     *
     * @return true when the folder could be opened.
     */
    public boolean openFolder() {
        if (!this.backgroundsDir.exists()) {
            this.backgroundsDir.mkdirs();
        }

        try {
            Class<?> desktopClass = Class.forName("java.awt.Desktop");
            Object desktop = desktopClass.getMethod("getDesktop").invoke(null);
            desktopClass.getMethod("open", File.class).invoke(desktop, this.backgroundsDir);
            return true;
        } catch (Throwable t) {
            if (UrlOpener.open(this.backgroundsDir.toURI().toString())) {
                return true;
            }

            PhiLogger.warn("PhiTitleBackgroundLibrary - cannot open the backgrounds folder");
            return false;
        }
    }

    /**
     * @return the built-in entry (the first one, created on demand if the list is empty).
     */
    private Entry builtinEntry() {
        if (this.entries.isEmpty()) {
            return new Entry(true, BUILTIN, null);
        }

        return this.entries.get(0);
    }

    /**
     * @return true when the file name ends with a supported image extension.
     */
    private static boolean hasSupportedExtension(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);

        for (String extension : EXTENSIONS) {
            if (name.endsWith(extension)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Copies the picked files into the background folder, never overwriting an existing file (a
     * colliding name gets a {@code -1}, {@code -2}, ... suffix instead).
     *
     * @param sources the picked files.
     * @return the number of imported files.
     */
    private int copyIntoLibrary(List<File> sources) {
        if (!this.backgroundsDir.exists()) {
            this.backgroundsDir.mkdirs();
        }

        int imported = 0;

        for (File source : sources) {
            if (source == null || !source.isFile() || !hasSupportedExtension(source)) {
                continue;
            }

            File target = new File(this.backgroundsDir, source.getName());

            if (target.getAbsolutePath().equals(source.getAbsolutePath())) {
                continue; // already inside the library
            }

            target = resolveAvailableName(source);

            try {
                Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                imported++;
            } catch (IOException e) {
                PhiLogger.warn("PhiTitleBackgroundLibrary - cannot import " + source.getName());
            }
        }

        return imported;
    }

    /**
     * @return a target file whose name does not collide with any existing file in the folder.
     */
    private File resolveAvailableName(File source) {
        String name = source.getName();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";

        File candidate = new File(this.backgroundsDir, name);
        int index = 1;

        while (candidate.exists()) {
            candidate = new File(this.backgroundsDir, base + "-" + index + extension);
            index++;
        }

        return candidate;
    }

    /**
     * Reads the persisted selection; missing or broken files yield the built-in artwork.
     */
    private String readPersisted() {
        if (!this.configFile.isFile()) {
            return BUILTIN;
        }

        Properties properties = PhiConfigIO.readPropertiesOrNull(this.configFile,
                "PhiTitleBackgroundLibrary - ");
        if (properties == null) {
            return BUILTIN;
        }

        String value = properties.getProperty(KEY_BACKGROUND, BUILTIN);

        if (value == null || value.trim().isEmpty()) {
            return BUILTIN;
        }

        return value.trim();
    }

    /**
     * Writes the persisted selection.
     *
     * @param key the key of the selected entry.
     */
    private void writePersisted(String key) {
        Properties properties = new Properties();
        properties.setProperty(KEY_BACKGROUND, key);

        PhiConfigIO.saveProperties(this.configFile, properties, null,
                "PhiTitleBackgroundLibrary - ");
    }

    /**
     * One entry of the library: the built-in artwork or one image file.
     */
    public static final class Entry {

        private final boolean builtin;
        private final String name;
        private final File file;

        private Entry(boolean builtin, String name, File file) {
            this.builtin = builtin;
            this.name = name;
            this.file = file;
        }

        /**
         * @return true when this entry is the built-in artwork (its {@link #file()} is {@code null}).
         */
        public boolean isBuiltin() {
            return this.builtin;
        }

        /**
         * @return the display name (the file name, or {@link #BUILTIN} for the built-in artwork).
         */
        public String name() {
            return this.name;
        }

        /**
         * @return the image file on disk, or {@code null} for the built-in artwork.
         */
        public File file() {
            return this.file;
        }

        /**
         * @return the key persisted for this entry.
         */
        public String key() {
            return this.builtin ? BUILTIN : this.name;
        }
    }
}
