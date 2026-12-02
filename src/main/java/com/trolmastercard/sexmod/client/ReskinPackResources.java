package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.reskin.ReskinApplier;
import com.trolmastercard.sexmod.reskin.ReskinEntry;
import com.trolmastercard.sexmod.reskin.ReskinReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

/**
 * An applied reskin pack as a resource pack. It serves only the files {@link ReskinApplier#plan} picked, at the places this
 * port's characters load them from, so a pack laid out at any depth, in a zip or a RAR, replaces a character's geometry,
 * animations and textures without anything on disk being touched. Geometry and animation files are checked once when the pack
 * opens (decoys dropped, known typos repaired); textures are read when the game asks for them.
 */
final class ReskinPackResources extends AbstractPackResources {
    private final ReskinEntry entry;
    private final Map<String, IoSupplier<InputStream>> files = new HashMap<>();

    ReskinPackResources(PackLocationInfo location, ReskinEntry entry, List<ReskinApplier.Op> plan) {
        super(location);
        this.entry = entry;
        for (ReskinApplier.Op op : plan) {
            try {
                if (op.kind() == ReskinApplier.Kind.TEXTURE) {
                    this.files.put(op.path(), () -> {
                        byte[] bytes = ReskinReader.read(this.entry, op.name());
                        if (bytes == null) throw new IOException("missing " + op.name());
                        return new ByteArrayInputStream(ReskinReader.salvagePng(bytes));
                    });
                    continue;
                }
                byte[] bytes = ReskinReader.read(entry, op.name());
                if (bytes == null) continue;
                if (op.kind() == ReskinApplier.Kind.WEAR_CFG) {
                    // a part's cfg is plain text and small; it is served as it is and checked when the parts are read
                    if (bytes.length <= 16 * 1024) this.files.put(op.path(), () -> new ByteArrayInputStream(bytes));
                    continue;
                }
                String text = new String(bytes, StandardCharsets.UTF_8);
                String prepared = op.kind() == ReskinApplier.Kind.GEO ? ReskinApplier.prepareGeoJson(text) : ReskinApplier.prepareAnimationJson(text);
                if (prepared == null) continue;
                byte[] checked = prepared.getBytes(StandardCharsets.UTF_8);
                this.files.put(op.path(), () -> new ByteArrayInputStream(checked));
            } catch (IOException | RuntimeException exception) {
                Main.LOGGER.warn("Could not read {} from the reskin pack {}: {}", op.name(), entry.displayName, exception.toString());
            }
        }
    }

    /** How many files the pack serves. */
    int size() {
        return this.files.size();
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... elements) {
        if (elements.length == 1 && elements[0].equals("pack.mcmeta")) {
            byte[] meta = ("{\"pack\":{\"pack_format\":75,\"description\":\"" + this.entry.displayName.replaceAll("[^A-Za-z0-9 ._-]", "_") + "\"}}").getBytes(StandardCharsets.UTF_8);
            return () -> new ByteArrayInputStream(meta);
        }
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier location) {
        if (type != PackType.CLIENT_RESOURCES || !location.getNamespace().equals(Main.MODID)) return null;
        return this.files.get(location.getPath());
    }

    @Override
    public void listResources(PackType type, String namespace, String prefix, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES || !namespace.equals(Main.MODID)) return;
        for (Map.Entry<String, IoSupplier<InputStream>> file : this.files.entrySet()) {
            if (file.getKey().startsWith(prefix)) output.accept(Identifier.fromNamespaceAndPath(namespace, file.getKey()), file.getValue());
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? Set.of(Main.MODID) : Set.of();
    }

    @Override
    public void close() {}
}
