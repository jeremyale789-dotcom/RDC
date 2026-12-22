package com.ruletas;

import java.util.List;

/** Los 16 colores del chat de Minecraft. */
public final class RuletaColors {
    public static final List<String> NAMES = List.of("black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
            "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white");
    public static final int[] RGB = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA,
            0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    private RuletaColors() {}

    /** Acepta un nombre ("red") o un hexadecimal ("#ff8800"). Si no entiende nada devuelve blanco. */
    public static int parse(String s) {
        if (s == null) return 0xFFFFFF;
        s = s.trim().toLowerCase();
        int i = NAMES.indexOf(s);
        if (i >= 0) return RGB[i];
        try {
            if (s.startsWith("#")) s = s.substring(1);
            return Integer.parseInt(s, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return 0xFFFFFF;
        }
    }
}
