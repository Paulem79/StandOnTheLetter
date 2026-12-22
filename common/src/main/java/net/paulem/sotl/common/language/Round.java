package net.paulem.sotl.common.language;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** @param letters by client locale, never empty */
public record Round(Map<String, Letter> letters) {
    public Round {
        letters = Collections.unmodifiableMap(new LinkedHashMap<>(letters));
    }

    /** Someone who joined after the draw gets the first letter. */
    public Letter letter(String locale) {
        Letter letter = letters.get(locale);
        return letter != null ? letter : letters.values().iterator().next();
    }
}
