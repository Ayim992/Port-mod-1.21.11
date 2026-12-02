package com.trolmastercard.sexmod.reskin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.trolmastercard.sexmod.Main;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The index of the custom model archive on GitHub, so the downloader can offer single packs instead of the whole ~560 MB
 * {@code main.zip}. One API call ({@code git/trees/main?recursive=1}) lists every pack file with its size; the answer is cached
 * for a day so GitHub's anonymous limit of 60 requests an hour never matters. Every {@code .zip}, {@code .rar} and {@code .7z}
 * blob is one pickable pack; it downloads from the raw file URL and keeps its {@code <girl>/<pack>} place under the
 * custom-models folder. Nothing here touches Minecraft.
 */
public final class ArchiveIndex {
    public static final String DEFAULT_TREE_URL = "https://api.github.com/repos/ReverseEngineeringEnthusiasts/Jenny-Mod-Custom-Models-Archive/git/trees/main?recursive=1";
    public static final String DEFAULT_RAW_BASE = "https://raw.githubusercontent.com/ReverseEngineeringEnthusiasts/Jenny-Mod-Custom-Models-Archive/main/";
    private static final long CACHE_TTL_MS = 24L * 60L * 60L * 1000L;
    private static final int MAX_PACKS = 20_000;
    private static final long MAX_BODY = 32L * 1024L * 1024L;

    /** One pack file in the archive. */
    public static final class Pack {
        public final String path;
        public final String name;
        public final String group;
        public final long size;
        public final String url;

        Pack(String path, long size, String rawBase) {
            this.path = path;
            this.size = size;
            int slash = path.lastIndexOf('/');
            String file = slash < 0 ? path : path.substring(slash + 1);
            int dot = file.lastIndexOf('.');
            this.name = dot > 0 ? file.substring(0, dot) : file;
            this.group = slash < 0 ? "" : path.substring(0, path.indexOf('/'));
            this.url = rawBase + encodePath(path);
        }

        @Override
        public String toString() {
            return this.path;
        }
    }

    /** What the screen shows. */
    public record State(boolean loading, boolean loaded, String error, List<Pack> packs) {}

    private static volatile State state = new State(false, false, null, List.of());
    private static volatile boolean loading;
    private static volatile Path cacheFile = Path.of("sexmod", "custom_models", "archive_index.json");
    private static volatile String treeUrl = System.getProperty("sexmod.archive.tree", DEFAULT_TREE_URL);
    private static volatile String rawBase = System.getProperty("sexmod.archive.raw", DEFAULT_RAW_BASE);

    private ArchiveIndex() {}

    /** Points the index at a cache file and, for tests, at another server. */
    public static void configure(Path cache, String tree, String raw) {
        cacheFile = cache;
        treeUrl = tree == null ? DEFAULT_TREE_URL : tree;
        rawBase = raw == null ? DEFAULT_RAW_BASE : raw;
        synchronized (ArchiveIndex.class) {
            state = new State(false, false, null, List.of());
        }
    }

    /** Where the fetched list is cached; the server it comes from is left as it is. */
    public static void setCacheFile(Path cache) {
        cacheFile = cache;
    }

    public static State state() {
        return state;
    }

    /** Loads the cached index while it is fresh, otherwise fetches it on a worker thread. */
    public static void loadAsync(boolean force) {
        synchronized (ArchiveIndex.class) {
            if (loading) return;
            if (!force) {
                List<Pack> cached = readCache(false);
                if (cached != null) {
                    state = new State(false, true, null, cached);
                    return;
                }
            }
            loading = true;
            state = new State(true, false, null, state.packs());
        }
        Thread thread = new Thread(() -> {
            try {
                List<Pack> packs = fetchTree();
                writeCache(packs);
                state = new State(false, true, null, packs);
            } catch (Throwable throwable) {
                List<Pack> cached = readCache(true);
                if (cached != null) state = new State(false, true, "Could not refresh the archive list: " + throwable.getMessage(), cached);
                else state = new State(false, false, "Could not load the archive list: " + throwable.getMessage(), List.of());
                Main.LOGGER.warn("The model archive index is unavailable: {}", throwable.toString());
            } finally {
                synchronized (ArchiveIndex.class) {
                    loading = false;
                }
            }
        }, "sexmod-model-index");
        thread.setDaemon(true);
        thread.start();
    }

    static List<Pack> fetchTree() throws IOException {
        HttpURLConnection connection = (HttpURLConnection)URI.create(treeUrl).toURL().openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "sexmod-model-index");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            int code = connection.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code + " from the archive API");
            try (InputStream in = connection.getInputStream()) {
                byte[] body = in.readNBytes((int)MAX_BODY + 1);
                if (body.length > MAX_BODY) throw new IOException("the archive list is too big");
                return parseTree(new String(body, StandardCharsets.UTF_8), rawBase);
            }
        } finally {
            connection.disconnect();
        }
    }

    /** Reads the GitHub tree JSON: every pack blob with a safe relative path. */
    public static List<Pack> parseTree(String json, String raw) {
        List<Pack> packs = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonArray tree = root.has("tree") && root.get("tree").isJsonArray() ? root.getAsJsonArray("tree") : new JsonArray();
        for (JsonElement element : tree) {
            if (!element.isJsonObject() || packs.size() >= MAX_PACKS) continue;
            JsonObject blob = element.getAsJsonObject();
            if (!blob.has("type") || !"blob".equals(blob.get("type").getAsString()) || !blob.has("path")) continue;
            String path = blob.get("path").getAsString();
            if (!isPackFile(path) || !safePath(path)) continue;
            packs.add(new Pack(path, blob.has("size") ? Math.max(0L, blob.get("size").getAsLong()) : 0L, raw));
        }
        packs.sort(Comparator.comparing((Pack pack) -> pack.group, String.CASE_INSENSITIVE_ORDER).thenComparing(pack -> pack.name, String.CASE_INSENSITIVE_ORDER));
        return packs;
    }

    static boolean isPackFile(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        return lower.endsWith(".zip") || lower.endsWith(".rar") || lower.endsWith(".7z");
    }

    /** A relative path that stays inside its folder and carries no control characters. */
    static boolean safePath(String path) {
        if (path.isEmpty() || path.startsWith("/") || path.contains("\\") || path.chars().anyMatch(c -> c < 32 || c == 127)) return false;
        for (String segment : path.split("/", -1)) if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) return false;
        return true;
    }

    /** Percent-encodes every path segment and keeps the slashes. */
    static String encodePath(String path) {
        StringBuilder out = new StringBuilder(path.length() + 16);
        String[] parts = path.split("/", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) out.append('/');
            out.append(URLEncoder.encode(parts[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return out.toString();
    }

    private static List<Pack> readCache(boolean allowStale) {
        Path file = cacheFile;
        if (!Files.isRegularFile(file)) return null;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            long fetched = root.has("fetched") ? root.get("fetched").getAsLong() : 0L;
            if (!allowStale && System.currentTimeMillis() - fetched > CACHE_TTL_MS) return null;
            List<Pack> packs = new ArrayList<>();
            for (JsonElement element : root.has("packs") ? root.getAsJsonArray("packs") : new JsonArray()) {
                if (!element.isJsonObject() || !element.getAsJsonObject().has("p")) continue;
                JsonObject object = element.getAsJsonObject();
                String path = object.get("p").getAsString();
                if (isPackFile(path) && safePath(path) && packs.size() < MAX_PACKS) packs.add(new Pack(path, object.has("s") ? Math.max(0L, object.get("s").getAsLong()) : 0L, rawBase));
            }
            return packs.isEmpty() ? null : packs;
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    private static void writeCache(List<Pack> packs) {
        try {
            Path file = cacheFile;
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("fetched", System.currentTimeMillis());
            JsonArray array = new JsonArray();
            for (Pack pack : packs) {
                JsonObject object = new JsonObject();
                object.addProperty("p", pack.path);
                object.addProperty("s", pack.size);
                array.add(object);
            }
            root.add("packs", array);
            Files.writeString(file, root.toString(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            Main.LOGGER.warn("Could not cache the model archive index: {}", exception.toString());
        }
    }
}
