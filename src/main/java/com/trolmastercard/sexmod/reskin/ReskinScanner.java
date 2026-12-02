package com.trolmastercard.sexmod.reskin;

import be.stef.rar.Unrar5j;
import be.stef.rar4.Rar4HeaderParser;
import be.stef.rar4.blocks.Rar4FileBlock;
import be.stef.rar5.Rar5Reader;
import be.stef.rar5.blocks.Rar5FileBlock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Looks for custom-model packs. It walks the folder at any depth and indexes every {@code .zip} (from the central directory) and
 * {@code .rar} (from the headers), noting geometry, textures, animations, which character each is for, and the best preview
 * picture, all without unpacking anything. Nothing on disk is moved or changed.
 */
public final class ReskinScanner {
    /** The folder names a character's assets live under ({@code assets/sexmod/geo/<girl>/...}). */
    public static final List<String> GIRLS = List.of("jenny", "ellie", "allie", "bee", "bia", "galath", "goblin", "kobold", "luna", "slime", "cat", "manglelie");
    /** A pack with more entries than this is left alone. */
    private static final int MAX_ENTRIES = 50_000;
    private static final int MAX_DEPTH = 8;

    private ReskinScanner() {}

    public static List<ReskinEntry> scan(Path root) {
        List<ReskinEntry> found = new ArrayList<>();
        if (root != null && Files.isDirectory(root)) walk(root, root, 0, found);
        return found;
    }

    private static void walk(Path root, Path directory, int depth, List<ReskinEntry> found) {
        if (depth > MAX_DEPTH) return;
        try (Stream<Path> kids = Files.list(directory)) {
            for (Path kid : (Iterable<Path>)kids.sorted()::iterator) {
                String name = kid.getFileName().toString();
                if (Files.isDirectory(kid)) {
                    // Packs a server pushed are mounted on their own, and a download in progress is not a pack yet.
                    if (depth == 0 && name.equals("servers")) continue;
                    if (name.startsWith(".")) continue;
                    walk(root, kid, depth + 1, found);
                } else {
                    String lower = name.toLowerCase(Locale.ROOT);
                    if (lower.endsWith(".zip") || lower.endsWith(".rar")) {
                        ReskinEntry entry = index(kid);
                        if (entry != null) found.add(entry);
                    }
                }
            }
        } catch (IOException ignored) {
            // an unreadable folder is skipped
        }
    }

    /** Indexes one archive into its entry (metadata only). */
    public static ReskinEntry index(Path file) {
        String lower = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".zip")) return indexZip(file);
        if (lower.endsWith(".rar")) return indexRar(file);
        return null;
    }

    private static ReskinEntry indexZip(Path file) {
        ReskinEntry entry = new ReskinEntry(file, ReskinEntry.Kind.ZIP);
        try (ZipFile zip = new ZipFile(file.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry item = entries.nextElement();
                if (item.isDirectory()) continue;
                if (entry.files.size() >= MAX_ENTRIES) {
                    entry.error = "too many files";
                    break;
                }
                add(entry, item.getName(), item.getSize());
            }
        } catch (IOException | RuntimeException exception) {
            entry.error = exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
        return finish(entry);
    }

    private static ReskinEntry indexRar(Path file) {
        ReskinEntry entry = new ReskinEntry(file, ReskinEntry.Kind.RAR);
        try {
            int format = Unrar5j.detectFormat(file.toAbsolutePath().toString());
            if (format == Unrar5j.FORMAT_RAR5) {
                Rar5Reader reader = new Rar5Reader();
                if (!reader.read(file.toFile())) {
                    entry.error = "RAR5 headers could not be read (corrupt or encrypted)";
                    return finish(entry);
                }
                for (Rar5FileBlock block : reader.getFileBlocks()) {
                    if (block == null || block.isDirectory() || block.getFileName() == null || block.getFileName().isEmpty()) continue;
                    if (entry.files.size() >= MAX_ENTRIES) {
                        entry.error = "too many files";
                        break;
                    }
                    add(entry, block.getFileName(), Math.max(0L, block.getUnpackedSize()));
                }
            } else if (format == Unrar5j.FORMAT_RAR4) {
                Rar4HeaderParser parser = new Rar4HeaderParser();
                if (!parser.parse(file.toFile())) {
                    entry.error = "RAR4 headers could not be read (corrupt or encrypted)";
                    return finish(entry);
                }
                for (Rar4FileBlock block : parser.getFileBlocks()) {
                    if (block == null || block.isDirectory() || block.getFileName() == null || block.getFileName().isEmpty()) continue;
                    if (entry.files.size() >= MAX_ENTRIES) {
                        entry.error = "too many files";
                        break;
                    }
                    add(entry, block.getFileName(), Math.max(0L, block.getUnpackedSize()));
                }
            } else {
                entry.error = "not a RAR archive";
            }
        } catch (Throwable throwable) {
            entry.error = throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
        }
        return finish(entry);
    }

    private static void add(ReskinEntry entry, String name, long size) {
        if (!ReskinReader.safeName(name) && entry.error == null) entry.error = "the archive has an unsafe file name: " + name;
        entry.files.add(new ReskinEntry.FileInfo(name, size));
        entry.totalSize += Math.max(0L, size);
        classify(entry, name);
    }

    /** Sorts one entry name into geometry, texture, animation or cfg, finds its character and the preview picture. */
    static void classify(ReskinEntry entry, String name) {
        String low = name.replace('\\', '/').toLowerCase(Locale.ROOT);
        String girl = detectGirl(low);
        if (low.endsWith(".cfg")) entry.hasCfg = true;
        if (low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg")) {
            if (low.endsWith("pack.png") || low.endsWith("pack.jpg")) entry.previewName = name;
            else if (entry.previewName == null) entry.previewName = name;
        }
        if (low.endsWith(".geo.json") || (low.endsWith(".json") && low.contains("/geo/"))) {
            entry.hasGeo = true;
            if (girl != null) entry.girls.add(girl);
        }
        if (low.contains("/textures/") && (low.endsWith(".png") || low.endsWith(".jpg"))) {
            entry.hasTexture = true;
            if (girl != null) entry.girls.add(girl);
        }
        if (low.contains("/animations/") && low.endsWith(".json")) {
            entry.hasAnimation = true;
            if (girl != null) entry.girls.add(girl);
        }
        // The old flat layout: assets/<girl>.geo.json, without assets/sexmod/.
        if (low.matches("assets/[a-z0-9]+[^/]*\\.geo\\.json") && !low.contains("/sexmod/")) {
            entry.hasLegacyFlat = true;
            entry.hasGeo = true;
            int dot = low.indexOf('.', 7);
            if (dot > 7) entry.girls.add(low.substring(7, dot));
        }
    }

    /** The character a path is for: the first folder named after one. */
    static String detectGirl(String lowerPath) {
        for (String segment : lowerPath.split("/")) if (GIRLS.contains(segment)) return segment;
        return null;
    }

    private static ReskinEntry finish(ReskinEntry entry) {
        if (entry.previewName == null) {
            for (ReskinEntry.FileInfo info : entry.files) {
                if (info.name().toLowerCase(Locale.ROOT).endsWith(".png")) {
                    entry.previewName = info.name();
                    break;
                }
            }
        }
        return entry;
    }
}
