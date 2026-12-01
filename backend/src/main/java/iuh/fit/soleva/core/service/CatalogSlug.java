package iuh.fit.soleva.core.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

final class CatalogSlug {
    private CatalogSlug() {}

    static String generate(String name, String fallback, Predicate<String> exists) {
        String base = Normalizer.normalize(name.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd')
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (base.isEmpty()) base = fallback;
        base = shorten(base, 180);
        String candidate = base;
        for (int suffix = 2; exists.test(candidate); suffix++) {
            String tail = "-" + suffix;
            candidate = shorten(base, 180 - tail.length()) + tail;
        }
        return candidate;
    }

    private static String shorten(String value, int length) {
        return value.substring(0, Math.min(value.length(), length)).replaceAll("-+$", "");
    }
}
