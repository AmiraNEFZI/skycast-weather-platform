package com.ms1.ms1.util;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Builds the stable String identifier exposed as {@code villeId}.
 * Examples: {@code "Sfax" -> "sfax"}, {@code "La Marsa" -> "la-marsa"}, {@code "Béja" -> "beja"}.
 */
public final class SlugUtils {

    private SlugUtils() {
    }

    public static String slugify(String input) {
        if (input == null) {
            return "city";
        }
        String slug = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace("ß", "ss")
                .replace("ø", "o")
                .replace("Ø", "O")
                .replace("æ", "ae")
                .replace("Æ", "AE")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+", "")
                .replaceAll("-+$", "");
        return slug.isBlank() ? "city" : slug;
    }
}
