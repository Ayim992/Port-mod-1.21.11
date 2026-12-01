package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlType;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/** The bone names each character model exposes, collected the first time it is rendered (the wardrobe lists them). */
public final class BoneCatalog {
    private static final Map<GirlType, Set<String>> BONES = new EnumMap<>(GirlType.class);

    private BoneCatalog() {}

    public static synchronized void record(GirlType type, Collection<String> names) {
        if (type == null) return;
        BONES.computeIfAbsent(type, ignored -> new TreeSet<>()).addAll(names);
    }

    public static synchronized Set<String> bones(GirlType type) {
        return new TreeSet<>(BONES.getOrDefault(type, Set.of()));
    }
}
