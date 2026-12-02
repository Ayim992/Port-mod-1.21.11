package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.wear.WearCfg;
import com.trolmastercard.sexmod.wear.WearPart;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;

/**
 * The wear parts the loaded resource packs offer: every {@code assets/sexmod/wear/<name>.cfg}, read again on each resource reload.
 * A part's geometry is {@code geckolib/models/wear/<name>.geo.json} and its picture {@code textures/wear/<name>.png}. A cfg that
 * does not parse is left out and its reason kept in {@link #errors()}.
 */
@EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT)
public final class WearRegistry extends SimplePreparableReloadListener<WearRegistry.Loaded> {
    private static final int MAX_CFG = 16 * 1024;
    private static volatile Map<String, WearPart> parts = Map.of();
    private static volatile Map<String, String> errors = Map.of();

    record Loaded(Map<String, WearPart> parts, Map<String, String> errors) {}

    @SubscribeEvent
    public static void register(AddClientReloadListenersEvent event) {
        event.addListener(Main.id("wear_parts"), new WearRegistry());
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<String, WearPart> found = new LinkedHashMap<>();
        Map<String, String> problems = new LinkedHashMap<>();
        Map<Identifier, Resource> files = manager.listResources("wear", id -> id.getNamespace().equals(Main.MODID) && id.getPath().endsWith(".cfg"));
        for (Map.Entry<Identifier, Resource> file : files.entrySet()) {
            String path = file.getKey().getPath();
            String name = path.substring("wear/".length(), path.length() - ".cfg".length());
            if (name.contains("/")) continue;
            try (BufferedReader reader = file.getValue().openAsReader()) {
                char[] buffer = new char[MAX_CFG + 1];
                int read = reader.read(buffer);
                if (read > MAX_CFG) {
                    problems.put(name, "the cfg is too big");
                    continue;
                }
                WearCfg.Result result = WearCfg.parse(name, read <= 0 ? "" : new String(buffer, 0, read));
                if (result.part() != null) found.put(name, result.part());
                else problems.put(name, result.error());
            } catch (IOException exception) {
                problems.put(name, exception.toString());
            }
        }
        return new Loaded(found, problems);
    }

    @Override
    protected void apply(Loaded loaded, ResourceManager manager, ProfilerFiller profiler) {
        parts = Map.copyOf(loaded.parts());
        errors = Map.copyOf(loaded.errors());
        if (!loaded.errors().isEmpty()) Main.LOGGER.warn("Wear parts with problems: {}", loaded.errors());
    }

    public static Collection<WearPart> all() {
        return parts.values();
    }

    public static Map<String, String> errors() {
        return errors;
    }

    public static WearPart get(String name) {
        return parts.get(name);
    }

    /** The parts the character can wear, by name. */
    public static List<WearPart> forGirl(GirlType type) {
        List<WearPart> list = new ArrayList<>();
        for (WearPart part : parts.values()) if (part.fits(type.id)) list.add(part);
        list.sort(java.util.Comparator.comparing(WearPart::name));
        return list;
    }

    /** The named parts that exist, fit the character and show in her state (dressed or nude), in the order named. */
    public static List<WearPart> resolve(List<String> names, GirlType type, boolean dressed) {
        List<WearPart> list = new ArrayList<>();
        for (String name : names) {
            WearPart part = parts.get(name);
            if (part != null && part.fits(type.id) && part.shownWhen(dressed)) list.add(part);
        }
        return list;
    }
}
