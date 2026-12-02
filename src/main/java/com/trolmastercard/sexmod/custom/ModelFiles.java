package com.trolmastercard.sexmod.custom;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.CRC32;

/**
 * The rules for custom-model files, shared by the server that sends them and the client that stores them: a pack is a folder of
 * plain resource-pack data (models, animations, textures), identified by a short safe name, with a bounded number of bounded files.
 */
public final class ModelFiles {
    public static final Set<String> EXTENSIONS = Set.of("json", "png", "cfg", "mcmeta", "txt");
    public static final int MAX_FILES = 400;
    public static final long MAX_FILE = 16L * 1024 * 1024;
    public static final long MAX_PACK = 128L * 1024 * 1024;
    public static final int CHUNK = 500 * 1024;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.-]{1,64}");
    private static final Pattern SEGMENT = Pattern.compile("[A-Za-z0-9_.-]{1,100}");

    /** One file of a pack, relative to the pack folder with forward slashes. */
    public record FileEntry(String path, long size) {}

    /** A pack on offer: its name, how many files and bytes it has and a checksum over names and contents. */
    public record PackInfo(String name, int files, long size, long hash) {}

    private ModelFiles() {}

    public static boolean validName(String name) {
        return NAME.matcher(name).matches() && !name.equals(".") && !name.equals("..");
    }

    /** A relative path of safe segments with an allowed extension: nothing that could leave the pack folder. */
    public static boolean validPath(String path) {
        if (path.isEmpty() || path.length() > 400 || path.startsWith("/") || path.contains("\\")) return false;
        String[] segments = path.split("/", -1);
        if (segments.length > 10) return false;
        for (String segment : segments) {
            if (!SEGMENT.matcher(segment).matches() || segment.equals(".") || segment.equals("..")) return false;
        }
        String last = segments[segments.length - 1];
        int dot = last.lastIndexOf('.');
        return dot > 0 && EXTENSIONS.contains(last.substring(dot + 1).toLowerCase());
    }

    public static List<FileEntry> list(Path pack) throws IOException {
        List<FileEntry> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(pack, 10)) {
            for (Path path : (Iterable<Path>)walk.filter(Files::isRegularFile)::iterator) {
                String relative = pack.relativize(path).toString().replace('\\', '/');
                if (!validPath(relative)) continue;
                long size = Files.size(path);
                if (size > MAX_FILE) continue;
                files.add(new FileEntry(relative, size));
                if (files.size() >= MAX_FILES) break;
            }
        }
        files.sort((a, b) -> a.path().compareTo(b.path()));
        return files;
    }

    public static PackInfo describe(Path pack) throws IOException {
        List<FileEntry> files = list(pack);
        CRC32 crc = new CRC32();
        long total = 0;
        for (FileEntry file : files) {
            total += file.size();
            crc.update(file.path().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            crc.update(Files.readAllBytes(pack.resolve(file.path())));
        }
        return new PackInfo(pack.getFileName().toString(), files.size(), total, crc.getValue());
    }
}
