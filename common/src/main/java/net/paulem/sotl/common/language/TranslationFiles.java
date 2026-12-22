package net.paulem.sotl.common.language;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class TranslationFiles {
    private TranslationFiles() {
    }

    public static Map<String, String> readBlockNames(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return readBlockNames(reader);
        }
    }

    public static Map<String, String> readBlockNames(Reader reader) {
        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
        Map<String, String> names = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (entry.getKey().startsWith("block.") && entry.getValue().isJsonPrimitive()) {
                names.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
        return names;
    }
}
