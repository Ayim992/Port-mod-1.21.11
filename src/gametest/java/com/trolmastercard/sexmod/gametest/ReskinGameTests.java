package com.trolmastercard.sexmod.gametest;

import com.sun.net.httpserver.HttpServer;
import com.trolmastercard.sexmod.reskin.ArchiveIndex;
import com.trolmastercard.sexmod.reskin.ModelDownloadManager;
import com.trolmastercard.sexmod.reskin.ReskinApplier;
import com.trolmastercard.sexmod.reskin.ReskinEntry;
import com.trolmastercard.sexmod.reskin.ReskinReader;
import com.trolmastercard.sexmod.reskin.ReskinScanner;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.gametest.framework.GameTestHelper;

/** The reskin pack scanner, the plan that places a pack's files, the archive index and the resumable downloader. */
final class ReskinGameTests {
    private ReskinGameTests() {}

    static void add(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("reskin_zip_is_scanned_and_planned_for_this_ports_layout", ReskinGameTests::zipScan);
        tests.put("reskin_decoys_are_dropped_and_typos_repaired", ReskinGameTests::decoys);
        tests.put("reskin_rar5_is_scanned_unpacked_and_cannot_climb_out", ReskinGameTests::rar);
        tests.put("model_archive_index_keeps_only_safe_pack_paths", ReskinGameTests::index);
        tests.put("model_downloader_pauses_resumes_with_a_range_and_refuses_unsafe_paths", ReskinGameTests::download);
    }

    private static Path temp(String name) throws IOException {
        Path dir = Files.createTempDirectory("sexmod_" + name);
        dir.toFile().deleteOnExit();
        return dir;
    }

    private static void zip(Path file, Map<String, byte[]> entries) throws IOException {
        Files.createDirectories(file.getParent());
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(file))) {
            for (var entry : entries.entrySet()) {
                out.putNextEntry(new ZipEntry(entry.getKey()));
                out.write(entry.getValue());
                out.closeEntry();
            }
        }
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static void zipScan(GameTestHelper h) {
        try {
            Path root = temp("reskin_zip");
            Map<String, byte[]> files = new LinkedHashMap<>();
            files.put("SUKUNA/assets/sexmod/geo/jenny/JennyDressed.geo.json", text("{\"minecraft:geometry\":[]}"));
            files.put("SUKUNA/assets/sexmod/textures/entity/jenny/Jenny.png", new byte[] {1, 2, 3});
            files.put("SUKUNA/assets/sexmod/animations/jenny/jenny.animation.json", text("{\"animations\":{}}"));
            files.put("SUKUNA/assets/sexmod/lang/en_us.json", text("{}"));
            files.put("SUKUNA/assets/sexmod/sounds/x.ogg", new byte[] {1});
            files.put("SUKUNA/assets/sexmod/textures/../../../escape.png", new byte[] {1});
            files.put("SUKUNA/pack.png", new byte[] {9, 9});
            zip(root.resolve("jenny/sukuna.zip"), files);
            zip(root.resolve("servers/skipped.zip"), Map.of("assets/sexmod/textures/a.png", new byte[] {1}));
            List<ReskinEntry> found = ReskinScanner.scan(root);
            h.assertTrue(found.size() == 1 && found.get(0).displayName.equals("sukuna.zip"), "the pack under servers/ is left to the server code, got " + found);
            ReskinEntry entry = found.get(0);
            h.assertTrue(entry.hasGeo && entry.hasTexture && entry.hasAnimation && entry.girls.contains("jenny"), "geometry, texture and animation of Jenny, got " + entry);
            h.assertTrue("SUKUNA/pack.png".equals(entry.previewName), "pack.png is the preview");
            h.assertTrue(entry.error != null, "the climbing name is flagged, so the pack cannot be applied");
            List<String> paths = new ArrayList<>();
            for (var op : ReskinApplier.plan(entry)) paths.add(op.path());
            h.assertTrue(paths.contains("geckolib/models/jenny/jennydressed.geo.json"), "geometry lands in this port's model folder, got " + paths);
            h.assertTrue(paths.contains("textures/entity/jenny/jenny.png"), "the texture keeps its place, lower case, got " + paths);
            h.assertTrue(paths.contains("geckolib/animations/jenny/jenny.animation.json"), "animations land in the animation folder, got " + paths);
            h.assertTrue(paths.size() == 3, "lang, sounds and the climbing path are not part of a reskin, got " + paths);
            byte[] texture = ReskinReader.read(entry, "assets/sexmod/textures/entity/jenny/jenny.png");
            h.assertTrue(texture != null && texture.length == 3, "the nested, differently cased name is found in the archive");
            h.succeed();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void decoys(GameTestHelper h) {
        h.assertTrue(ReskinApplier.isDecoy("{\"minecraft:geometry\":[{\"description\":{\"identifier\":\"geometry.fake_01\"}}]}"), "a fake geometry is a decoy");
        h.assertTrue(ReskinApplier.prepareGeoJson("{\"animations\":{}}") == null, "an animation file in the geo folder is no geometry");
        String geo = ReskinApplier.prepareGeoJson("{\"format_version\": \"1.8.0\", \"minecraft:geometry\": []}");
        h.assertTrue(geo != null && geo.contains("\"1.12.0\"") && !geo.contains("1.8.0"), "an old format version is pinned to 1.12.0, got " + geo);
        h.assertTrue(ReskinApplier.prepareAnimationJson("{\"animations\":{\"a\":{\"x\":\"NaN-1*\"}}}").contains("\"NaN-1\""), "the trailing star typo is repaired");
        h.assertTrue(ReskinApplier.prepareAnimationJson("{\"animations\":{\"_pad\":1}}") == null, "a padded decoy is dropped");
        h.assertTrue(!ReskinApplier.validPath("textures/../x.png") && !ReskinApplier.validPath("Textures/a.png") && ReskinApplier.validPath("textures/entity/a_b-1.png"), "paths are plain and lower case");
        byte[] png = new byte[64];
        System.arraycopy(new byte[] {(byte)0x89, 'P', 'N', 'G', 13, 10, 26, 10}, 0, png, 0, 8);
        System.arraycopy(new byte[] {'I', 'E', 'N', 'D', (byte)0xAE, 'B', '`', (byte)0x82}, 0, png, 20, 8);
        h.assertTrue(ReskinReader.salvagePng(png).length == 28, "junk after the PNG's end chunk is cut off");
        h.succeed();
    }

    // ---- RAR5, written by hand: stored (uncompressed) files are enough to prove the headers and the unpacking ----

    private static void vint(ByteArrayOutputStream out, long value) {
        while (value >= 0x80) {
            out.write((int)(value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write((int)value);
    }

    private static byte[] block(byte[] header) {
        ByteArrayOutputStream size = new ByteArrayOutputStream();
        vint(size, header.length);
        CRC32 crc = new CRC32();
        crc.update(size.toByteArray());
        crc.update(header);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        long value = crc.getValue();
        for (int i = 0; i < 4; i++) out.write((int)(value >>> (8 * i)) & 0xFF);
        out.writeBytes(size.toByteArray());
        out.writeBytes(header);
        return out.toByteArray();
    }

    private static byte[] rar5(Map<String, byte[]> files) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[] {0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00});
        ByteArrayOutputStream main = new ByteArrayOutputStream();
        vint(main, 1);
        vint(main, 0);
        vint(main, 0);
        out.writeBytes(block(main.toByteArray()));
        for (var file : files.entrySet()) {
            byte[] data = file.getValue();
            CRC32 crc = new CRC32();
            crc.update(data);
            ByteArrayOutputStream header = new ByteArrayOutputStream();
            vint(header, 2);
            vint(header, 0x02);
            vint(header, data.length);
            vint(header, 0x04);
            vint(header, data.length);
            vint(header, 0x20);
            long value = crc.getValue();
            for (int i = 0; i < 4; i++) header.write((int)(value >>> (8 * i)) & 0xFF);
            vint(header, 0);
            vint(header, 1);
            byte[] name = file.getKey().getBytes(StandardCharsets.UTF_8);
            vint(header, name.length);
            header.writeBytes(name);
            out.writeBytes(block(header.toByteArray()));
            out.writeBytes(data);
        }
        ByteArrayOutputStream end = new ByteArrayOutputStream();
        vint(end, 5);
        vint(end, 0);
        vint(end, 0);
        out.writeBytes(block(end.toByteArray()));
        return out.toByteArray();
    }

    private static void rar(GameTestHelper h) {
        try {
            Path root = temp("reskin_rar");
            Path cache = root.resolve("cache");
            ReskinReader.setCacheRoot(cache);
            Map<String, byte[]> files = new LinkedHashMap<>();
            files.put("pack/assets/sexmod/textures/entity/bia/bia.png", new byte[] {5, 6, 7, 8});
            files.put("pack/assets/sexmod/geo/bia/biadressed.geo.json", text("{\"minecraft:geometry\":[]}"));
            Files.write(root.resolve("bia.rar"), rar5(files));
            ReskinEntry entry = ReskinScanner.index(root.resolve("bia.rar"));
            h.assertTrue(entry.kind == ReskinEntry.Kind.RAR && entry.error == null && entry.files.size() == 2, "the RAR5 headers are read, got " + entry);
            h.assertTrue(entry.hasGeo && entry.hasTexture && entry.girls.contains("bia"), "Bia's geometry and texture are found, got " + entry);
            byte[] texture = ReskinReader.read(entry, "assets/sexmod/textures/entity/bia/bia.png");
            h.assertTrue(texture != null && texture.length == 4 && texture[3] == 8, "the stored file is unpacked into the cache");
            h.assertTrue(ReskinApplier.plan(entry).size() == 2, "both files are planned");
            // A name that climbs out of its folder: the pack is flagged and never unpacked.
            Map<String, byte[]> evil = new LinkedHashMap<>();
            evil.put("../escape.txt", new byte[] {1});
            evil.put("assets/sexmod/textures/a.png", new byte[] {1});
            Files.write(root.resolve("evil.rar"), rar5(evil));
            ReskinEntry bad = ReskinScanner.index(root.resolve("evil.rar"));
            h.assertTrue(bad.error != null, "the unsafe name is flagged, got " + bad);
            boolean refused = false;
            try {
                ReskinReader.read(bad, "assets/sexmod/textures/a.png");
            } catch (IOException exception) {
                refused = true;
            }
            h.assertTrue(refused, "an archive with an unsafe name is not unpacked");
            h.assertTrue(!Files.exists(root.resolve("escape.txt")) && !Files.exists(cache.resolve("escape.txt")), "nothing was written outside the cache");
            h.succeed();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void index(GameTestHelper h) {
        String json = "{\"tree\":["
                + "{\"type\":\"blob\",\"path\":\"jenny/Pink Dress.zip\",\"size\":1234},"
                + "{\"type\":\"blob\",\"path\":\"bia/blue.rar\",\"size\":99},"
                + "{\"type\":\"blob\",\"path\":\"bia/readme.md\",\"size\":5},"
                + "{\"type\":\"tree\",\"path\":\"jenny\"},"
                + "{\"type\":\"blob\",\"path\":\"../escape.zip\",\"size\":1},"
                + "{\"type\":\"blob\",\"path\":\"/abs.zip\",\"size\":1},"
                + "{\"type\":\"blob\",\"path\":\"a\\\\b.zip\",\"size\":1},"
                + "{\"type\":\"blob\",\"path\":\"x/../y.7z\",\"size\":1}]}";
        var packs = ArchiveIndex.parseTree(json, "https://raw.example/main/");
        h.assertTrue(packs.size() == 2, "only the two safe pack files are kept, got " + packs);
        h.assertTrue(packs.get(0).path.equals("bia/blue.rar") && packs.get(1).path.equals("jenny/Pink Dress.zip"), "sorted by group then name, got " + packs);
        h.assertTrue(packs.get(1).url.equals("https://raw.example/main/jenny/Pink%20Dress.zip") && packs.get(1).name.equals("Pink Dress") && packs.get(1).group.equals("jenny"), "the url is encoded, got " + packs.get(1).url);
        h.succeed();
    }

    // ---- the downloader, against a server on this machine that slows each chunk and honours Range ----

    /** The test server ticks as fast as it can, so a wait on a real transfer sleeps a little on every check. */
    private static void nap() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static HttpServer server;
    private static Path root;
    private static byte[] big;
    private static final List<String> RANGES = new CopyOnWriteArrayList<>();

    private static void download(GameTestHelper h) {
        try {
            root = temp("reskin_download");
            big = new byte[640 * 1024];
            new java.util.Random(7).nextBytes(big);
            RANGES.clear();
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/tree", exchange -> {
                byte[] body = text("{\"tree\":[{\"type\":\"blob\",\"path\":\"jenny/big.zip\",\"size\":" + big.length + "}]}");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.createContext("/raw/", exchange -> {
                String range = exchange.getRequestHeaders().getFirst("Range");
                int start = 0;
                if (range != null) {
                    RANGES.add(range);
                    start = Integer.parseInt(range.substring("bytes=".length(), range.indexOf('-')));
                }
                exchange.sendResponseHeaders(range == null ? 200 : 206, big.length - start);
                var out = exchange.getResponseBody();
                try {
                    for (int at = start; at < big.length; at += 32 * 1024) {
                        out.write(big, at, Math.min(32 * 1024, big.length - at));
                        out.flush();
                        try {
                            Thread.sleep(60);
                        } catch (InterruptedException interrupted) {
                            break;
                        }
                    }
                } catch (IOException failed) {
                }
                exchange.close();
            });
            server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
            server.start();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            ArchiveIndex.configure(root.resolve("archive_index.json"), base + "/tree", base + "/raw/");
            ArchiveIndex.loadAsync(true);
            var manager = ModelDownloadManager.INSTANCE;
            long[] partAtPause = {-1};
            h.startSequence()
                    .thenWaitUntil(() -> { nap(); h.assertTrue(ArchiveIndex.state().loaded() && ArchiveIndex.state().packs().size() == 1, "the index loads from the server, got " + ArchiveIndex.state()); })
                    .thenExecute(() -> {
                        boolean started = manager.start(ArchiveIndex.state().packs(), root, () -> {});
                        h.assertTrue(started, "the batch starts");
                    })
                    .thenWaitUntil(() -> { nap(); h.assertTrue(manager.snapshot().currentDone() > 64 * 1024, "bytes arrive, got " + manager.snapshot()); })
                    .thenExecute(manager::pause)
                    .thenWaitUntil(() -> { nap(); h.assertTrue(manager.snapshot().status() == ModelDownloadManager.Status.PAUSED, "it pauses, got " + manager.snapshot().status()); })
                    .thenExecute(() -> {
                        try {
                            Path part = root.resolve("jenny/big.zip.part");
                            partAtPause[0] = Files.isRegularFile(part) ? Files.size(part) : -1;
                            h.assertTrue(partAtPause[0] > 0 && partAtPause[0] < big.length, "a partial file is kept, got " + partAtPause[0]);
                            h.assertTrue(!Files.exists(root.resolve("jenny/big.zip")), "the pack is not there yet");
                            manager.resume();
                        } catch (IOException exception) {
                            throw new IllegalStateException(exception);
                        }
                    })
                    .thenWaitUntil(() -> { nap(); h.assertTrue(manager.snapshot().status() == ModelDownloadManager.Status.DONE, "it finishes, got " + manager.snapshot()); })
                    .thenExecute(() -> {
                        try {
                            h.assertTrue(java.util.Arrays.equals(Files.readAllBytes(root.resolve("jenny/big.zip")), big), "the file is complete and identical");
                            h.assertTrue(!Files.exists(root.resolve("jenny/big.zip.part")), "no partial file is left");
                            h.assertTrue(RANGES.stream().anyMatch(range -> range.startsWith("bytes=") && Long.parseLong(range.substring(6, range.indexOf('-'))) == partAtPause[0]), "the resume asked for the rest with a Range header, saw " + RANGES);
                        } catch (IOException exception) {
                            throw new IllegalStateException(exception);
                        } finally {
                            manager.cancel();
                            server.stop(0);
                            ArchiveIndex.configure(Path.of("sexmod", "custom_models", "archive_index.json"), null, null);
                        }
                    })
                    .thenSucceed();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
