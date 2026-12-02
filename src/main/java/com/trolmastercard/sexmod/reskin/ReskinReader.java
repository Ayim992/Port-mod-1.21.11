package com.trolmastercard.sexmod.reskin;

import be.stef.rar.Unrar5j;
import be.stef.rar4.Rar4Extractor;
import be.stef.rar5.Rar5Extractor;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.jspecify.annotations.Nullable;

/**
 * Reads the bytes of one file in a pack when a preview or an apply asks for it. A zip is read straight out of the archive. The
 * RAR library can only unpack a whole archive, so the first read from a RAR unpacks it once into a cache folder (never into the
 * player's own folders) and later reads are plain file reads. Nothing here touches Minecraft.
 */
public final class ReskinReader {
    /** No single file in a pack may be bigger than this once unpacked. */
    public static final long MAX_ENTRY = 64L * 1024L * 1024L;
    private static final String MARKER = ".extracted";
    private static final Map<String, Path> RAR_CACHE = new ConcurrentHashMap<>();
    /** Where unpacked RAR archives go; the client points this at its own folder. */
    private static volatile Path cacheRoot = Path.of(System.getProperty("java.io.tmpdir"));

    private ReskinReader() {}

    public static void setCacheRoot(Path root) {
        cacheRoot = root;
        RAR_CACHE.clear();
    }

    /** The whole file as the archive spells it, or null when the archive has no such file. */
    public static byte @Nullable [] read(ReskinEntry entry, String name) throws IOException {
        String actual = entry.resolveName(name);
        if (actual == null) return null;
        if (entry.kind == ReskinEntry.Kind.ZIP) {
            try (ZipFile zip = new ZipFile(entry.source.toFile())) {
                ZipEntry item = zip.getEntry(actual);
                if (item == null) return null;
                if (item.getSize() > MAX_ENTRY) throw new IOException(actual + " is too big");
                try (InputStream in = zip.getInputStream(item)) {
                    return readAll(in);
                }
            }
        }
        // The RAR library unpacks every file, so an archive with a name that climbs out of its folder is not unpacked at all.
        for (ReskinEntry.FileInfo info : entry.files) if (!safeName(info.name())) throw new IOException("the archive has an unsafe file name: " + info.name());
        Path base = extractRar(entry.source);
        Path file = safeChild(base, actual);
        if (file == null || !Files.isRegularFile(file)) return null;
        if (Files.size(file) > MAX_ENTRY) throw new IOException(actual + " is too big");
        return Files.readAllBytes(file);
    }

    /** The folder a RAR archive was unpacked into (unpacking it on first use). */
    public static Path extractRar(Path archive) throws IOException {
        String key = archive.toAbsolutePath().normalize().toString();
        Path cached = RAR_CACHE.get(key);
        if (cached != null && Files.isDirectory(cached)) return cached;
        synchronized (RAR_CACHE) {
            cached = RAR_CACHE.get(key);
            if (cached != null && Files.isDirectory(cached)) return cached;
            Path dir = cacheRoot.resolve("sexmod_reskin_" + sha1(key + "|" + Files.size(archive) + "|" + Files.getLastModifiedTime(archive).toMillis()));
            if (!Files.isRegularFile(dir.resolve(MARKER))) {
                deleteTree(dir);
                Files.createDirectories(dir);
                Rar5Extractor.showProgress = false;
                Rar4Extractor.showProgress = false;
                try {
                    Unrar5j.extract(archive.toAbsolutePath().toString(), dir.toAbsolutePath().toString(), "");
                } catch (Throwable throwable) {
                    // A failed unpack is remembered too, so it is not retried on every read.
                }
                Files.write(dir.resolve(MARKER), new byte[0]);
            }
            RAR_CACHE.put(key, dir);
            return dir;
        }
    }

    /** A name inside an archive that stays in its folder: relative, no {@code ..} segment, no drive or control characters. */
    public static boolean safeName(String name) {
        String path = name.replace('\\', '/');
        if (path.isEmpty() || path.startsWith("/") || path.contains(":") || path.chars().anyMatch(c -> c < 32 || c == 127)) return false;
        for (String segment : path.split("/", -1)) if (segment.equals("..")) return false;
        return true;
    }

    /** A child of {@code base}, or null when {@code relative} would leave it. */
    static @Nullable Path safeChild(Path base, String relative) {
        Path normalBase = base.toAbsolutePath().normalize();
        Path file = normalBase.resolve(relative.replace('\\', '/')).normalize();
        return file.startsWith(normalBase) && !file.equals(normalBase) ? file : null;
    }

    /** A picture that may carry junk after its last PNG chunk is cut at the end chunk, so the decoder gets a clean file. */
    public static byte[] salvagePng(byte[] bytes) {
        int end = indexOf(bytes, "IEND");
        return end >= 8 && end + 8 < bytes.length ? Arrays.copyOf(bytes, end + 8) : bytes;
    }

    private static int indexOf(byte[] haystack, String needle) {
        byte[] wanted = needle.getBytes(StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i <= haystack.length - wanted.length; i++) {
            for (int j = 0; j < wanted.length; j++) if (haystack[i + j] != wanted[j]) continue outer;
            return i;
        }
        return -1;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buffer = new byte[65536];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) > 0) {
            total += read;
            if (total > MAX_ENTRY) throw new IOException("file is too big");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static String sha1(String text) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8))) hex.append(String.format("%02x", b & 0xff));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException exception) {
            return Integer.toHexString(text.hashCode());
        }
    }

    private static void deleteTree(Path path) {
        if (!Files.exists(path)) return;
        try (var walk = Files.walk(path)) {
            for (Path entry : (Iterable<Path>)walk.sorted(java.util.Comparator.reverseOrder())::iterator) Files.deleteIfExists(entry);
        } catch (IOException ignored) {
            // best effort
        }
    }
}
