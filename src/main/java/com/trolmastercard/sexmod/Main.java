package com.trolmastercard.sexmod;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Main.MODID)
public class Main {
    public static final String MODID = "sexmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public Main(IEventBus modBus) {
        LOGGER.info("sexmod NeoForge 1.21.11 port: scaffold loaded");
    }
}
