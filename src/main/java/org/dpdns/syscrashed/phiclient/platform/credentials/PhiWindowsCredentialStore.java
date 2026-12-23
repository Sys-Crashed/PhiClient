package org.dpdns.syscrashed.phiclient.platform.credentials;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.WString;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

/**
 * Windows Credential Manager adapter with a process-memory fallback (package
 * {@code org.dpdns.syscrashed.phiclient.platform.credentials}).
 *
 * <p>Credentials are stored as generic credentials under
 * {@code PhiClient/MicrosoftAccount/<accountId>}. When JNA or the native API is unavailable, the
 * new token remains available only for the current process; no plaintext fallback file is ever
 * created.</p>
 */
public final class PhiWindowsCredentialStore implements PhiCredentialStore {

    private static final String TARGET_PREFIX = "PhiClient/MicrosoftAccount/";
    private static final String USER_NAME = "PhiClient";
    private static final String COMMENT = "PhiClient Microsoft account credential";
    private static final int CRED_TYPE_GENERIC = 1;
    private static final int CRED_PERSIST_LOCAL_MACHINE = 2;
    private static final int ERROR_NOT_FOUND = 1168;
    private static final int MAX_BLOB_BYTES = 5 * 512;
    private static final int MAX_TOKEN_CHARS = 4096;
    private static final int CREDENTIAL_SCHEMA = 1;

    /** Minimal Advapi32 binding needed for generic credentials. */
    public interface Advapi32 extends StdCallLibrary {

        boolean CredReadW(String targetName, int type, int flags,
                          PointerByReference credential);

        boolean CredWriteW(CREDENTIALW credential, int flags);

        boolean CredDeleteW(String targetName, int type, int flags);

        void CredFree(Pointer buffer);
    }

    /** Win32 FILETIME layout used inside CREDENTIALW. */
    public static final class FileTime extends Structure {

        public int lowDateTime;
        public int highDateTime;

        @Override
        protected List getFieldOrder() {
            return Arrays.asList("lowDateTime", "highDateTime");
        }
    }

    /** Win32 CREDENTIALW layout. */
    public static final class CREDENTIALW extends Structure {

        public int flags;
        public int type;
        public WString targetName;
        public WString comment;
        public FileTime lastWritten = new FileTime();
        public int credentialBlobSize;
        public Pointer credentialBlob;
        public int persist;
        public int attributeCount;
        public Pointer attributes;
        public WString targetAlias;
        public WString userName;

        public CREDENTIALW() {
        }

        public CREDENTIALW(Pointer pointer) {
            super(pointer);
            read();
        }

        @Override
        protected List getFieldOrder() {
            return Arrays.asList("flags", "type", "targetName", "comment", "lastWritten",
                    "credentialBlobSize", "credentialBlob", "persist", "attributeCount",
                    "attributes", "targetAlias", "userName");
        }
    }

    private final Map<String, String> memory = new HashMap<String, String>();
    private Advapi32 advapi32;
    private boolean nativeReady;

    /**
     * Loads the native binding once. Failure silently selects the memory-only fallback.
     */
    public PhiWindowsCredentialStore() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            return;
        }
        try {
            this.advapi32 = (Advapi32) Native.loadLibrary("advapi32", Advapi32.class,
                    W32APIOptions.UNICODE_OPTIONS);
            this.nativeReady = true;
        } catch (Throwable throwable) {
            this.advapi32 = null;
            this.nativeReady = false;
            PhiLogger.warn("PhiWindowsCredentialStore - Credential Manager unavailable; "
                    + "Microsoft credentials will last only for this process");
        }
    }

    @Override
    public synchronized LoadResult load(String accountId) {
        if (!isValidAccountId(accountId)) {
            return LoadResult.empty(LoadStatus.ERROR);
        }
        String memoryToken = this.memory.get(accountId);
        if (memoryToken != null) {
            return LoadResult.found(memoryToken);
        }
        if (!this.nativeReady) {
            return LoadResult.empty(LoadStatus.UNAVAILABLE);
        }

        PointerByReference reference = new PointerByReference();
        boolean read = this.advapi32.CredReadW(target(accountId), CRED_TYPE_GENERIC, 0,
                reference);
        if (!read) {
            return Native.getLastError() == ERROR_NOT_FOUND
                    ? LoadResult.empty(LoadStatus.MISSING)
                    : LoadResult.empty(LoadStatus.ERROR);
        }

        Pointer pointer = reference.getValue();
        try {
            CREDENTIALW credential = new CREDENTIALW(pointer);
            if (credential.credentialBlob == null || credential.credentialBlobSize <= 0
                    || credential.credentialBlobSize > MAX_BLOB_BYTES) {
                return LoadResult.empty(LoadStatus.ERROR);
            }
            byte[] blob = credential.credentialBlob.getByteArray(0,
                    credential.credentialBlobSize);
            String token = decodeToken(blob);
            if (token == null) {
                return LoadResult.empty(LoadStatus.ERROR);
            }
            this.memory.put(accountId, token);
            return LoadResult.found(token);
        } catch (Throwable throwable) {
            return LoadResult.empty(LoadStatus.ERROR);
        } finally {
            if (pointer != null) {
                this.advapi32.CredFree(pointer);
            }
        }
    }

    @Override
    public synchronized StoreStatus store(String accountId, String refreshToken) {
        if (!isValidAccountId(accountId) || !isValidToken(refreshToken)) {
            return StoreStatus.FAILED;
        }

        byte[] blob = encodeToken(refreshToken);
        if (blob.length > MAX_BLOB_BYTES) {
            this.memory.put(accountId, refreshToken);
            return StoreStatus.MEMORY_ONLY;
        }
        if (!this.nativeReady || !writeNative(accountId, blob)) {
            this.memory.put(accountId, refreshToken);
            return StoreStatus.MEMORY_ONLY;
        }

        this.memory.put(accountId, refreshToken);
        return StoreStatus.PERSISTED;
    }

    @Override
    public synchronized boolean delete(String accountId) {
        if (!isValidAccountId(accountId)) {
            return false;
        }
        this.memory.remove(accountId);
        if (!this.nativeReady) {
            return true;
        }
        if (this.advapi32.CredDeleteW(target(accountId), CRED_TYPE_GENERIC, 0)) {
            return true;
        }
        return Native.getLastError() == ERROR_NOT_FOUND;
    }

    @Override
    public boolean isPersistent() {
        return this.nativeReady;
    }

    private boolean writeNative(String accountId, byte[] blob) {
        Memory memory = new Memory(Math.max(1, blob.length));
        memory.write(0, blob, 0, blob.length);

        CREDENTIALW credential = new CREDENTIALW();
        credential.flags = 0;
        credential.type = CRED_TYPE_GENERIC;
        credential.targetName = new WString(target(accountId));
        credential.comment = new WString(COMMENT);
        credential.credentialBlobSize = blob.length;
        credential.credentialBlob = memory;
        credential.persist = CRED_PERSIST_LOCAL_MACHINE;
        credential.attributeCount = 0;
        credential.attributes = null;
        credential.userName = new WString(USER_NAME);
        credential.write();

        return this.advapi32.CredWriteW(credential, 0);
    }

    private static byte[] encodeToken(String token) {
        JsonObject object = new JsonObject();
        object.addProperty("version", Integer.valueOf(CREDENTIAL_SCHEMA));
        object.addProperty("refreshToken", token);
        return object.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String decodeToken(byte[] blob) {
        try {
            JsonElement root = new JsonParser().parse(new String(blob, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) {
                return null;
            }
            JsonObject object = root.getAsJsonObject();
            JsonElement version = object.get("version");
            JsonElement token = object.get("refreshToken");
            if (version == null || !version.isJsonPrimitive()
                    || version.getAsInt() != CREDENTIAL_SCHEMA
                    || token == null || !token.isJsonPrimitive()) {
                return null;
            }
            String value = token.getAsString();
            return isValidToken(value) ? value : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String target(String accountId) {
        return TARGET_PREFIX + accountId;
    }

    private static boolean isValidAccountId(String accountId) {
        return accountId != null && !accountId.isEmpty() && accountId.length() <= 96;
    }

    private static boolean isValidToken(String token) {
        if (token == null || token.isEmpty() || token.length() > MAX_TOKEN_CHARS) {
            return false;
        }
        for (int index = 0; index < token.length(); index++) {
            if (Character.isISOControl(token.charAt(index))) {
                return false;
            }
        }
        return true;
    }
}
