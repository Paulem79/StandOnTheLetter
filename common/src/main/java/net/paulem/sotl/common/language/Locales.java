package net.paulem.sotl.common.language;

import java.util.Locale;
import java.util.regex.Pattern;

public final class Locales {
    private Locales() {
    }

    public static final String ENGLISH = "en_us";

    private static final Pattern VALID = Pattern.compile("[a-z]{2,4}_[a-z0-9]{2,8}");

    /** Comes from the client and ends up in file names, hence the validation. */
    public static String normalize(String locale) {
        if (locale == null) {
            return ENGLISH;
        }
        String code = locale.toLowerCase(Locale.ROOT).replace('-', '_');
        return !VALID.matcher(code).matches() || code.startsWith("en_") ? ENGLISH : code;
    }

    static String language(String locale) {
        return locale.substring(0, locale.indexOf('_'));
    }
}
