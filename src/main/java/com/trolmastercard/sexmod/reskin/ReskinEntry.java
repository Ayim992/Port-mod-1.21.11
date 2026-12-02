package com.trolmastercard.sexmod.reskin;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * One custom-model archive ({@code .zip} or {@code .rar}) found under the custom-models folder. It comes from the archive's
 * header or central directory only; nothing is unpacked while the list is built, so indexing hundreds of packs stays fast.
 * Bytes are read through {@link ReskinReader} when a preview or an apply asks for them. No Minecraft classes in here.
 */
public final class ReskinEntry {
    public enum Kind { ZIP, RAR }

    /** One file inside the archive: its path and the uncompressed size from the header. */
    public record FileInfo(String name, long size) {}

    public final Path source;
    public final Kind kind;
    public final String displayName;
    public final List<FileInfo> files = new ArrayList<>();
    public final Set<String> girls = new LinkedHashSet<>();

    public boolean hasGeo;
    public boolean hasTexture;
    public boolean hasAnimation;
    public boolean hasCfg;
    public boolean hasLegacyFlat;
    public @Nullable String previewName;
    public @Nullable String error;
    public long totalSize;

    public ReskinEntry(Path source, Kind kind) {
        this.source = source;
        this.kind = kind;
        this.displayName = source.getFileName().toString();
    }

    /** A resource-pack layout reskin: geometry together with a texture or animations. */
    public boolean isReskin() {
        return this.hasGeo && (this.hasTexture || this.hasAnimation);
    }

    public String girlSummary() {
        return this.girls.isEmpty() ? "?" : String.join("/", this.girls);
    }

    public String flagSummary() {
        StringBuilder text = new StringBuilder();
        if (this.hasGeo) text.append("geo ");
        if (this.hasTexture) text.append("tex ");
        if (this.hasAnimation) text.append("anim ");
        if (this.hasCfg) text.append("cfg ");
        if (this.hasLegacyFlat) text.append("legacy ");
        return text.toString().strip();
    }

    /** The archive's own spelling of a name: an exact match ignoring case, else one that ends with it. */
    public @Nullable String resolveName(String wanted) {
        String low = wanted.toLowerCase(Locale.ROOT);
        for (FileInfo info : this.files) if (info.name().toLowerCase(Locale.ROOT).equals(low)) return info.name();
        for (FileInfo info : this.files) if (info.name().toLowerCase(Locale.ROOT).endsWith("/" + low)) return info.name();
        return null;
    }

    /** The key a pack is saved under in the applied list: its path inside the custom-models folder. */
    public String id(Path root) {
        Path base = root.toAbsolutePath().normalize();
        Path path = this.source.toAbsolutePath().normalize();
        return (path.startsWith(base) ? base.relativize(path) : path).toString().replace('\\', '/');
    }

    @Override
    public String toString() {
        return this.displayName + " [" + this.flagSummary() + "] girls=" + this.girlSummary() + " files=" + this.files.size()
                + " size=" + this.totalSize + (this.error == null ? "" : " ERROR=" + this.error);
    }
}
