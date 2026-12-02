package com.trolmastercard.sexmod.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.reskin.ReskinApplier;
import com.trolmastercard.sexmod.reskin.ReskinEntry;
import com.trolmastercard.sexmod.reskin.ReskinReader;
import com.trolmastercard.sexmod.reskin.ReskinScanner;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * The reskin packs: the archives found under the custom-models folder, which of them are applied (a stack, the first one wins
 * where two replace the same file), and their thumbnails. The applied list is saved for each world (the save folder, or the
 * server address), so every world keeps its own look. Applying mounts a pack as a resource pack and reloads the resources;
 * nothing in the player's folders is moved or changed.
 */
public final class ReskinManager {
    public static final ReskinManager INSTANCE = new ReskinManager();
    private static final int MAX_THUMB = 64;
    private static final int MAX_THUMBS = 400;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "sexmod-reskin");
        thread.setDaemon(true);
        return thread;
    });
    private volatile @Nullable List<ReskinEntry> entries;
    /** The applied packs by their id in the folder, the winning one first. */
    private final List<String> applied = new CopyOnWriteArrayList<>();
    /** Applied packs whose archive is gone (id to name). */
    private final Map<String, String> missing = new ConcurrentHashMap<>();
    private volatile String mounted = "";
    private final Map<String, Identifier> thumbs = new ConcurrentHashMap<>();
    private final Map<String, NativeImage> pending = new ConcurrentHashMap<>();
    private final Map<String, Boolean> requested = new ConcurrentHashMap<>();
    private volatile String status = "";

    private ReskinManager() {}

    public Path root() {
        return ModelPacks.root();
    }

    public String status() {
        return this.status;
    }

    public void submit(Runnable task) {
        this.worker.execute(task);
    }

    /* ------------------------------------------------------------------ discovery */

    /** The packs in the folder (headers only, so this is quick); scanned once until {@link #rescan()}. */
    public List<ReskinEntry> scan() {
        List<ReskinEntry> local = this.entries;
        if (local != null) return local;
        synchronized (this) {
            if (this.entries == null) {
                try {
                    ReskinReader.setCacheRoot(this.root().resolve(".rar_cache"));
                    this.entries = new ArrayList<>(ReskinScanner.scan(this.root()));
                } catch (RuntimeException exception) {
                    this.entries = new ArrayList<>();
                    Main.LOGGER.error("Could not scan the custom model folder", exception);
                }
            }
            return this.entries;
        }
    }

    /** Looks at the folder again, after the player added archives or a download finished. */
    public synchronized void rescan() {
        this.entries = null;
        this.scan();
    }

    public @Nullable ReskinEntry find(String id) {
        for (ReskinEntry entry : this.scan()) if (entry.id(this.root()).equals(id)) return entry;
        return null;
    }

    public List<ReskinEntry> appliedEntries() {
        List<ReskinEntry> list = new ArrayList<>();
        for (String id : this.applied) {
            ReskinEntry entry = this.find(id);
            if (entry != null) list.add(entry);
        }
        return list;
    }

    public boolean isApplied(ReskinEntry entry) {
        return this.applied.contains(entry.id(this.root()));
    }

    /** Whether any applied pack is for this character (its asset folder name). */
    public boolean isReskinActiveFor(String girl) {
        for (ReskinEntry entry : this.appliedEntries()) if (entry.girls.contains(girl)) return true;
        return false;
    }

    public Map<String, String> missingPacks() {
        return this.missing;
    }

    /* ------------------------------------------------------------------ apply / revert */

    /** Applies a pack on top of the stack; returns a message for the player. */
    public Component apply(ReskinEntry entry) {
        if (entry.error != null) return Component.translatable("gui.sexmod.reskin.broken", entry.displayName, entry.error);
        if (ReskinApplier.plan(entry).isEmpty()) return Component.translatable("gui.sexmod.reskin.nothing", entry.displayName);
        String id = entry.id(this.root());
        this.applied.remove(id);
        this.applied.add(0, id);
        this.changed();
        return Component.translatable("gui.sexmod.reskin.applied", entry.displayName, ReskinApplier.plan(entry).size());
    }

    public void remove(ReskinEntry entry) {
        if (this.applied.remove(entry.id(this.root()))) this.changed();
    }

    /** Moves an applied pack up (-1) or down (+1) in the stack. */
    public void move(ReskinEntry entry, int delta) {
        String id = entry.id(this.root());
        int index = this.applied.indexOf(id);
        int target = index + delta;
        if (index < 0 || target < 0 || target >= this.applied.size()) return;
        this.applied.remove(index);
        this.applied.add(target, id);
        this.changed();
    }

    public void revertAll() {
        if (this.applied.isEmpty()) return;
        this.applied.clear();
        this.changed();
    }

    private void changed() {
        this.save();
        this.writeAudit();
        this.reloadIfNeeded();
    }

    /** What would be mounted now, as one string: the applied ids with the size and age of each archive. */
    private String signature() {
        StringBuilder text = new StringBuilder();
        for (ReskinEntry entry : this.appliedEntries()) {
            try {
                text.append(entry.id(this.root())).append('|').append(Files.size(entry.source)).append('|').append(Files.getLastModifiedTime(entry.source).toMillis()).append(';');
            } catch (IOException exception) {
                text.append(entry.id(this.root())).append(";");
            }
        }
        return text.toString();
    }

    private void reloadIfNeeded() {
        if (!this.signature().equals(this.mounted)) ModelPacks.reload();
    }

    /** Hands the applied packs to the pack repository, the winning pack with the greatest id (so it sits on top). */
    void mountPacks(Consumer<Pack> consumer) {
        List<ReskinEntry> list = this.appliedEntries();
        for (int i = 0; i < list.size(); i++) {
            ReskinEntry entry = list.get(i);
            try {
                String id = String.format("sexmod_reskin/%03d_%s", 999 - i, entry.displayName.toLowerCase().replaceAll("[^a-z0-9._-]", "_"));
                PackLocationInfo info = new PackLocationInfo(id, Component.literal(entry.displayName), PackSource.DEFAULT, Optional.empty());
                List<ReskinApplier.Op> plan = ReskinApplier.plan(entry);
                Pack.Metadata metadata = new Pack.Metadata(Component.translatable("gui.sexmod.reskin.pack"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
                Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
                    @Override
                    public net.minecraft.server.packs.PackResources openPrimary(PackLocationInfo location) {
                        return new ReskinPackResources(location, entry, plan);
                    }

                    @Override
                    public net.minecraft.server.packs.PackResources openFull(PackLocationInfo location, Pack.Metadata meta) {
                        return new ReskinPackResources(location, entry, plan);
                    }
                };
                consumer.accept(new Pack(info, supplier, metadata, new PackSelectionConfig(true, Pack.Position.TOP, false)));
            } catch (RuntimeException exception) {
                Main.LOGGER.warn("Could not mount the reskin pack {}", entry.displayName, exception);
            }
        }
        this.mounted = this.signature();
    }

    /* ------------------------------------------------------------------ per world */

    /** The key of the world the player is in: the save folder, the server address, or null at the title screen. */
    public @Nullable String worldKey() {
        Minecraft client = Minecraft.getInstance();
        var server = client.getSingleplayerServer();
        if (server != null) {
            Path folder = server.getWorldPath(LevelResource.ROOT).normalize().getFileName();
            if (folder != null && !folder.toString().isEmpty()) return "single-" + folder;
        }
        var data = client.getCurrentServer();
        if (data != null && data.ip != null && !data.ip.isEmpty()) return "multi-" + data.ip;
        return null;
    }

    private Path worldFile(String key) {
        return this.root().getParent().resolve("reskins").resolve(key.replaceAll("[^A-Za-z0-9._-]", "_") + ".json");
    }

    private void save() {
        String key = this.worldKey();
        if (key == null) return;
        try {
            Path file = this.worldFile(key);
            Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("world", key);
            JsonArray array = new JsonArray();
            for (String id : this.applied) array.add(id);
            root.add("applied", array);
            Files.writeString(file, root.toString(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            Main.LOGGER.warn("Could not save the applied reskin packs: {}", exception.toString());
        }
    }

    /** Joining a world: applies the packs saved for it (a world with nothing saved keeps what is applied now). */
    public void loadForWorld(String key) {
        Path file = this.worldFile(key);
        if (!Files.isRegularFile(file)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            List<String> ids = new ArrayList<>();
            this.missing.clear();
            if (root.has("applied")) {
                for (var element : root.getAsJsonArray("applied")) {
                    String id = element.getAsString();
                    if (this.find(id) != null) ids.add(id);
                    else this.missing.put(id, id);
                }
            }
            this.applied.clear();
            this.applied.addAll(ids);
            this.writeAudit();
            this.reloadIfNeeded();
        } catch (IOException | RuntimeException exception) {
            Main.LOGGER.warn("Could not read the applied reskin packs for {}: {}", key, exception.toString());
        }
    }

    private void writeAudit() {
        try {
            Path file = this.root().getParent().resolve("reskin_audit.log");
            Files.createDirectories(file.getParent());
            StringBuilder text = new StringBuilder("# reskin audit " + new java.util.Date() + "\n");
            for (ReskinEntry entry : this.appliedEntries()) text.append("APPLIED  ").append(entry.displayName).append("  girls=").append(entry.girlSummary()).append('\n');
            for (var missingPack : this.missing.entrySet()) text.append("MISSING  ").append(missingPack.getValue()).append('\n');
            Files.writeString(file, text.append("# end\n").toString(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // the audit is best effort
        }
    }

    /* ------------------------------------------------------------------ thumbnails */

    /** The thumbnail of a pack once it is ready, else null (it is decoded in the background and uploaded on a later frame). */
    public @Nullable Identifier thumbnail(ReskinEntry entry) {
        String key = entry.source.toAbsolutePath().toString();
        Identifier ready = this.thumbs.get(key);
        if (ready != null) return ready;
        if (entry.previewName != null && this.requested.putIfAbsent(key, Boolean.TRUE) == null) {
            this.worker.execute(() -> {
                NativeImage image = decode(entry);
                if (image != null) this.pending.put(key, image);
            });
        }
        return null;
    }

    /** Uploads decoded thumbnails; call on the render thread. */
    public void uploadPending() {
        int budget = 4;
        for (var iterator = this.pending.entrySet().iterator(); iterator.hasNext() && budget > 0; ) {
            var next = iterator.next();
            iterator.remove();
            if (this.thumbs.size() >= MAX_THUMBS) {
                next.getValue().close();
                continue;
            }
            Identifier id = Main.id("reskin_thumb/" + Integer.toHexString(next.getKey().hashCode()) + "_" + this.thumbs.size());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "sexmod reskin thumbnail", next.getValue()));
            this.thumbs.put(next.getKey(), id);
            budget--;
        }
    }

    private static @Nullable NativeImage decode(ReskinEntry entry) {
        List<String> candidates = new ArrayList<>();
        if (entry.previewName != null) candidates.add(entry.previewName);
        for (ReskinEntry.FileInfo info : entry.files) {
            String low = info.name().toLowerCase(java.util.Locale.ROOT);
            if (low.endsWith(".png") && !info.name().equals(entry.previewName) && candidates.size() < 4) candidates.add(info.name());
        }
        for (String name : candidates) {
            try {
                byte[] bytes = ReskinReader.read(entry, name);
                if (bytes == null || !name.toLowerCase(java.util.Locale.ROOT).endsWith(".png")) continue;
                NativeImage image = NativeImage.read(ReskinReader.salvagePng(bytes));
                // A 1x1 placeholder with a lot of data behind it is a decoy.
                if (bytes.length > 4096 && image.getWidth() <= 4 && image.getHeight() <= 4) {
                    image.close();
                    continue;
                }
                return downscale(image);
            } catch (IOException | RuntimeException ignored) {
                // try the next picture
            }
        }
        return null;
    }

    private static NativeImage downscale(NativeImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        double scale = Math.min(1.0, (double)MAX_THUMB / Math.max(width, height));
        if (scale >= 1.0) return source;
        int newWidth = Math.max(1, (int)Math.round(width * scale));
        int newHeight = Math.max(1, (int)Math.round(height * scale));
        NativeImage out = new NativeImage(newWidth, newHeight, false);
        for (int y = 0; y < newHeight; y++) {
            for (int x = 0; x < newWidth; x++) out.setPixel(x, y, source.getPixel(Math.min(width - 1, (int)(x / scale)), Math.min(height - 1, (int)(y / scale))));
        }
        source.close();
        return out;
    }
}
