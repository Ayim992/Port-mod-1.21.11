package com.trolmastercard.sexmod.gametest;

import com.trolmastercard.sexmod.custom.ModelFiles;
import com.trolmastercard.sexmod.custom.ServerModels;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;

/** The rules for custom-model files and the server's registry of them. */
final class ModelGameTests {
    private ModelGameTests() {}

    static void add(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("custom_model_paths_cannot_escape_and_extensions_are_limited", ModelGameTests::paths);
        tests.put("server_custom_model_registry_lists_packs_and_hashes_them", ModelGameTests::registry);
    }

    private static void paths(GameTestHelper h) {
        h.assertTrue(ModelFiles.validPath("assets/sexmod/geckolib/models/jenny/jenny.geo.json"), "a model file is fine");
        h.assertTrue(ModelFiles.validPath("assets/sexmod/textures/entity/jenny/jenny.png"), "a texture is fine");
        h.assertTrue(!ModelFiles.validPath("../evil.json") && !ModelFiles.validPath("assets/../../evil.json") && !ModelFiles.validPath("/etc/passwd.json"), "no way out of the folder");
        h.assertTrue(!ModelFiles.validPath("assets\\evil.json") && !ModelFiles.validPath("a//b.json"), "no odd separators");
        h.assertTrue(!ModelFiles.validPath("mods/evil.jar") && !ModelFiles.validPath("run.exe") && !ModelFiles.validPath("noextension"), "only data files");
        h.assertTrue(ModelFiles.validName("my_pack-1.2") && !ModelFiles.validName("..") && !ModelFiles.validName("a/b") && !ModelFiles.validName(""), "pack names are plain");
        h.succeed();
    }

    private static void registry(GameTestHelper h) {
        var server = h.getLevel().getServer();
        Path root = server.getServerDirectory().resolve("sexmod_custom_models");
        Path pack = root.resolve("gametest_pack");
        try {
            Files.createDirectories(pack.resolve("assets/sexmod/textures"));
            Files.writeString(pack.resolve("assets/sexmod/test.json"), "{}");
            Files.writeString(pack.resolve("assets/sexmod/textures/readme.txt"), "hello");
            Files.writeString(pack.resolve("assets/sexmod/virus.exe"), "nope");
            var packs = ServerModels.scan(server);
            var info = packs.stream().filter(p -> p.name().equals("gametest_pack")).findFirst().orElse(null);
            h.assertTrue(info != null && info.files() == 2, "its two data files are on offer, the .exe is not, got " + info);
            long first = info.hash();
            Files.writeString(pack.resolve("assets/sexmod/test.json"), "{\"changed\":true}");
            var again = ServerModels.scan(server).stream().filter(p -> p.name().equals("gametest_pack")).findFirst().orElse(null);
            h.assertTrue(again != null && again.hash() != first, "a changed file changes the checksum");
            h.succeed();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } finally {
            try (var walk = Files.walk(pack)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            } catch (IOException ignored) {
            }
            ServerModels.scan(server);
        }
    }
}
