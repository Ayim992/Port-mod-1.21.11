package com.trolmastercard.sexmod;

import net.neoforged.bus.api.IEventBus;
import com.trolmastercard.sexmod.registry.ModSounds;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Main.MODID)
public class Main {
    public static final String MODID = "sexmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public Main(IEventBus modBus) {
        ModSounds.SOUNDS.register(modBus);
        printBanner();
    }

    private static void printBanner() {
        try (java.io.InputStream in = Main.class.getResourceAsStream("/banner.txt")) {
            if (in == null) return;
            new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                .lines().forEach(l -> LOGGER.info(l.replace("%VERSION%", "1.1.0")));
        } catch (java.io.IOException e) {
            LOGGER.warn("Could not read banner.txt: {}", e.toString());
        }
    }
}
