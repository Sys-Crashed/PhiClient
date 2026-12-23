package org.dpdns.syscrashed.phiclient.management.account;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthConfig;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Cached Microsoft-account skin heads (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 *
 * <p>The cache resolves the current skin through Mojang's public session profile, downloads only the
 * official texture host, crops the front face with its hat overlay into an 8x8 PNG, and stores it
 * under {@code PhiClient/cache/account-skins/}. Network work runs on one daemon worker; drawing only
 * asks for the cached file and never blocks on the network.</p>
 */
final class PhiAccountSkinCache {

    private static final String PROFILE_URL =
            "https://sessionserver.mojang.com/session/minecraft/profile/";
    private static final String LOG_PREFIX = "PhiAccountSkinCache - ";
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final int MAX_PROFILE_BYTES = 64 * 1024;
    private static final int MAX_SKIN_BYTES = 64 * 1024;
    private static final int MAX_TEXTURE_VALUE_LENGTH = 16 * 1024;
    private static final int HEAD_SIZE = 8;
    private static final int FACE_X = 8;
    private static final int FACE_Y = 8;
    private static final int HAT_X = 40;
    private static final int HAT_Y = 8;

    private final File directory;
    private final Object lock = new Object();
    private final Map<String, File> heads = new HashMap<String, File>();
    private final Map<String, String> preferredUrls = new HashMap<String, String>();
    private final Set<String> scanned = new HashSet<String>();
    private final Set<String> requested = new HashSet<String>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "PhiAccountSkin");
                    thread.setDaemon(true);
                    return thread;
                }
            });

    private boolean shutdown;

    /**
     * @param directory cache directory.
     */
    PhiAccountSkinCache(File directory) {
        if (directory == null) {
            throw new IllegalArgumentException("Skin cache directory must not be null.");
        }
        this.directory = directory.getAbsoluteFile();
    }

    /**
     * Returns a cached head when available and schedules at most one refresh for this account in the
     * current client run.
     *
     * @param account Microsoft account.
     * @return cached head PNG, or {@code null} while it is unavailable.
     */
    File head(PhiAccount account) {
        if (account == null || account.type() != PhiAccountType.MICROSOFT
                || !isSafeAccountId(account.accountId())) {
            return null;
        }

        String accountId = account.accountId();
        File cached;
        boolean schedule = false;
        synchronized (this.lock) {
            if (this.shutdown) {
                return null;
            }

            cached = this.heads.get(accountId);
            if (cached == null && this.scanned.add(accountId)) {
                cached = this.findNewest(accountId);
                if (cached != null) {
                    this.heads.put(accountId, cached);
                }
            }
            if (this.requested.add(accountId)) {
                schedule = true;
            }
        }

        if (schedule) {
            this.schedule(new Runnable() {
                @Override
                public void run() {
                    load(account);
                }
            });
        }
        return cached != null && cached.isFile() ? cached : null;
    }

    /**
     * Remembers the verified profile's active skin URL and caches its head without another profile
     * request.
     *
     * @param account Microsoft account.
     * @param skinUrl normalized active skin URL, or {@code null}.
     */
    void remember(PhiAccount account, String skinUrl) {
        if (account == null || account.type() != PhiAccountType.MICROSOFT
                || !isSafeAccountId(account.accountId())) {
            return;
        }
        String normalized = PhiMinecraftSkinUrl.normalize(skinUrl);
        String hash = PhiMinecraftSkinUrl.hash(normalized);
        if (hash == null) {
            return;
        }

        String accountId = account.accountId();
        File target = new File(this.directory, accountId + "-" + hash + ".png");
        writeCachedUrl(accountId, normalized);

        synchronized (this.lock) {
            if (this.shutdown) {
                return;
            }
            this.preferredUrls.put(accountId, normalized);
            if (target.isFile() && target.length() > 0L) {
                this.heads.put(accountId, target);
                return;
            }
        }
        this.schedule(new Runnable() {
            @Override
            public void run() {
                cacheFromUrl(account, normalized, hash);
            }
        });
    }

    /** Stops the background worker. Safe to call more than once. */
    void shutdown() {
        synchronized (this.lock) {
            if (this.shutdown) {
                return;
            }
            this.shutdown = true;
        }
        this.executor.shutdownNow();
    }

    private void schedule(final Runnable runnable) {
        try {
            this.executor.execute(runnable);
        } catch (RejectedExecutionException ignored) {
            // Shutdown closes the executor; a rejected refresh is harmless.
        }
    }

    private void load(PhiAccount account) {
        String accountId = account.accountId();
        String knownUrl;
        synchronized (this.lock) {
            knownUrl = this.preferredUrls.get(accountId);
        }
        if (knownUrl == null) {
            knownUrl = readCachedUrl(accountId);
        }
        if (knownUrl != null) {
            String knownHash = PhiMinecraftSkinUrl.hash(knownUrl);
            if (knownHash != null) {
                cacheFromUrl(account, knownUrl, knownHash);
                return;
            }
        }

        String compactUuid = account.uuid().replace("-", "");
        byte[] profileBody = readRemote(PROFILE_URL + compactUuid,
                MAX_PROFILE_BYTES, "application/json", "sessionserver.mojang.com");
        if (profileBody == null) {
            return;
        }

        String skinUrl = parseSkinUrl(new String(profileBody, StandardCharsets.UTF_8));
        String hash = PhiMinecraftSkinUrl.hash(skinUrl);
        if (hash == null) {
            return;
        }
        writeCachedUrl(accountId, skinUrl);
        cacheFromUrl(account, skinUrl, hash);
    }

    private void cacheFromUrl(PhiAccount account, String skinUrl, String hash) {
        String accountId = account.accountId();
        File target = new File(this.directory, accountId + "-" + hash + ".png");
        if (!target.isFile() || target.length() == 0L) {
            byte[] skin = readRemote(skinUrl, MAX_SKIN_BYTES, "image/png",
                    "textures.minecraft.net");
            byte[] head = cropHead(skin);
            if (head == null
                    || !PhiConfigIO.writeBytesAtomic(target, head, LOG_PREFIX)) {
                return;
            }
        }

        synchronized (this.lock) {
            if (this.shutdown) {
                return;
            }
            this.heads.put(accountId, target);
        }
        removeOlderFiles(accountId, target);
    }

    private File findNewest(String accountId) {
        File[] children = this.directory.isDirectory() ? this.directory.listFiles() : null;
        if (children == null) {
            return null;
        }

        String prefix = accountId + "-";
        File newest = null;
        for (File child : children) {
            if (child == null || !child.isFile() || !child.getName().startsWith(prefix)
                    || !child.getName().endsWith(".png")) {
                continue;
            }
            if (newest == null || child.lastModified() > newest.lastModified()) {
                newest = child;
            }
        }
        return newest;
    }

    private void removeOlderFiles(String accountId, File keep) {
        File[] children = this.directory.isDirectory() ? this.directory.listFiles() : null;
        if (children == null) {
            return;
        }

        String prefix = accountId + "-";
        for (File child : children) {
            if (child == null || child.equals(keep) || !child.isFile()
                    || !child.getName().startsWith(prefix)
                    || !child.getName().endsWith(".png")) {
                continue;
            }
            try {
                Files.deleteIfExists(child.toPath());
            } catch (IOException ignored) {
                // A stale cache entry is harmless and can be retried on a later run.
            }
        }
    }

    /**
     * Extracts the official skin URL from a session profile response.
     *
     * @param profileJson bounded profile response.
     * @return normalized HTTPS skin URL, or {@code null} when absent or invalid.
     */
    static String parseSkinUrl(String profileJson) {
        try {
            JsonElement rootElement = new JsonParser().parse(profileJson);
            if (rootElement == null || !rootElement.isJsonObject()) {
                return null;
            }
            JsonElement propertiesElement = rootElement.getAsJsonObject().get("properties");
            if (propertiesElement == null || !propertiesElement.isJsonArray()) {
                return null;
            }

            String encodedTextures = null;
            for (JsonElement element : propertiesElement.getAsJsonArray()) {
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                JsonObject property = element.getAsJsonObject();
                JsonElement name = property.get("name");
                JsonElement value = property.get("value");
                if (name != null && name.isJsonPrimitive()
                        && "textures".equals(name.getAsString())
                        && value != null && value.isJsonPrimitive()) {
                    encodedTextures = value.getAsString();
                    break;
                }
            }
            if (encodedTextures == null || encodedTextures.length() > MAX_TEXTURE_VALUE_LENGTH) {
                return null;
            }

            byte[] decoded = Base64.getDecoder().decode(encodedTextures);
            JsonElement texturesRoot = new JsonParser().parse(
                    new String(decoded, StandardCharsets.UTF_8));
            if (texturesRoot == null || !texturesRoot.isJsonObject()) {
                return null;
            }
            JsonElement texturesElement = texturesRoot.getAsJsonObject().get("textures");
            if (texturesElement == null || !texturesElement.isJsonObject()) {
                return null;
            }
            JsonElement skinElement = texturesElement.getAsJsonObject().get("SKIN");
            if (skinElement == null || !skinElement.isJsonObject()) {
                return null;
            }
            JsonElement urlElement = skinElement.getAsJsonObject().get("url");
            if (urlElement == null || !urlElement.isJsonPrimitive()) {
                return null;
            }
            return PhiMinecraftSkinUrl.normalize(urlElement.getAsString());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * Crops the front face and the modern hat overlay into one 8x8 PNG.
     *
     * @param skinBytes bounded official skin PNG.
     * @return head PNG, or {@code null} for an invalid image.
     */
    static byte[] cropHead(byte[] skinBytes) {
        BufferedImage skin = decodeSkin(skinBytes);
        if (skin == null) {
            return null;
        }

        BufferedImage head = new BufferedImage(HEAD_SIZE, HEAD_SIZE,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = head.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(skin, 0, 0, HEAD_SIZE, HEAD_SIZE,
                    FACE_X, FACE_Y, FACE_X + HEAD_SIZE, FACE_Y + HEAD_SIZE, null);
            if (skin.getHeight() >= 64) {
                graphics.setComposite(AlphaComposite.SrcOver);
                graphics.drawImage(skin, 0, 0, HEAD_SIZE, HEAD_SIZE,
                        HAT_X, HAT_Y, HAT_X + HEAD_SIZE, HAT_Y + HEAD_SIZE, null);
            }
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(head, "png", output)) {
                return null;
            }
            return output.toByteArray();
        } catch (IOException exception) {
            return null;
        }
    }

    private static BufferedImage decodeSkin(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }

        ImageInputStream input = null;
        ImageReader reader = null;
        try {
            input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes));
            if (input == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return null;
            }
            reader = readers.next();
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width != 64 || (height != 64 && height != 32)) {
                return null;
            }
            return reader.read(0);
        } catch (IOException exception) {
            return null;
        } catch (RuntimeException exception) {
            return null;
        } finally {
            if (reader != null) {
                reader.dispose();
            }
            IoUtils.closeQuietly(input);
        }
    }

    private File urlFile(String accountId) {
        return new File(this.directory, accountId + ".url");
    }

    private void writeCachedUrl(String accountId, String normalizedUrl) {
        PhiConfigIO.writeBytesAtomic(urlFile(accountId),
                normalizedUrl.getBytes(StandardCharsets.UTF_8), LOG_PREFIX);
    }

    private String readCachedUrl(String accountId) {
        byte[] bytes = PhiConfigIO.readBytesBounded(urlFile(accountId), 512);
        if (bytes == null) {
            return null;
        }
        return PhiMinecraftSkinUrl.normalize(
                new String(bytes, StandardCharsets.UTF_8).trim());
    }

    private static byte[] readRemote(String url, int maxBytes, String accept, String host) {
        HttpURLConnection connection = null;
        InputStream input = null;
        try {
            URL parsed = new URL(url);
            if (!"https".equalsIgnoreCase(parsed.getProtocol())
                    || !host.equalsIgnoreCase(parsed.getHost())
                    || (parsed.getPort() != -1 && parsed.getPort() != 443)
                    || parsed.getUserInfo() != null) {
                return null;
            }

            connection = (HttpURLConnection) parsed.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", PhiMicrosoftAuthConfig.USER_AGENT);
            connection.setRequestProperty("Accept", accept);
            if (connection.getResponseCode() != 200) {
                return null;
            }

            input = connection.getInputStream();
            return IoUtils.readAllBytes(input, maxBytes);
        } catch (IOException exception) {
            return null;
        } catch (RuntimeException exception) {
            return null;
        } finally {
            IoUtils.closeQuietly(input);
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static boolean isSafeAccountId(String accountId) {
        return accountId != null && accountId.matches("[A-Za-z0-9-]{1,64}");
    }
}
