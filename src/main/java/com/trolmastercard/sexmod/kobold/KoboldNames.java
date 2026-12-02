package com.trolmastercard.sexmod.kobold;

import net.minecraft.util.RandomSource;

/** Names for tribe members (the original's KoboldNames). */
public final class KoboldNames {
    private static final String[] NAMES = {"Vags", "Snis", "Suk", "Snok", "Orpu", "Dovni", "Ahza", "Zarbu", "Rupli", "Kagri", "Nud", "Gox", "Vum", "Snek", "Aglo",
            "Givlu", "Gukle", "Vutu", "Evni", "Kakla", "Tuks", "Nev", "Kugs", "Sneks", "Vihli", "Snuppu", "Sogi", "Guldo", "Durbi", "Hikbu", "Guv", "San", "Ken",
            "Nern", "Zogni", "Ahze", "Snoblo", "Snoggi", "Nutro", "Vekda", "Morn", "Snogs", "Teg", "Tigs", "Rokko", "Oblu", "Tihzi", "Mohru", "Sahsu", "Mahlu"};

    private KoboldNames() {}

    public static String random(RandomSource random) {
        return NAMES[random.nextInt(NAMES.length)];
    }
}
