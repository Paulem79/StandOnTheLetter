package net.paulem.sotl.common.language;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;

/** Serv only has English, other languages are downloaded from big brother Moyang when necessary. */
final class MojangTranslations {
    private static final String MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String RESOURCES_URL = "https://resources.download.minecraft.net/";

    private final String version;
    private final Path cacheDirectory;

    MojangTranslations(String version, Path cacheDirectory) {
        this.version = version;
        this.cacheDirectory = cacheDirectory.resolve(version);
    }

    /** {@code null} if Minecraft has no such language. */
    Map<String, String> blockNames(String locale) throws IOException, InterruptedException {
        Path file = cacheDirectory.resolve(locale + ".json");
        if (!Files.exists(file) && !download(locale, file)) {
            return null;
        }
        return TranslationFiles.readBlockNames(file);
    }

    private boolean download(String locale, Path file) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            JsonObject objects = json(client, assetIndexUrl(client)).getAsJsonObject("objects");
            JsonObject asset = objects.getAsJsonObject("minecraft/lang/" + locale + ".json");
            if (asset == null) {
                return false;
            }

            String hash = asset.get("hash").getAsString();
            byte[] content = get(client, RESOURCES_URL + hash.substring(0, 2) + "/" + hash);
            if (!sha1(content).equals(hash)) {
                throw new IOException("Corrupted download of " + locale + ".json");
            }

            // Well, in part because might break if not fully downloaded
            Files.createDirectories(cacheDirectory);
            Path partial = cacheDirectory.resolve(locale + ".json.part");
            Files.write(partial, content);
            Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        }
    }

    private String assetIndexUrl(HttpClient client) throws IOException, InterruptedException {
        for (JsonElement element : json(client, MANIFEST_URL).getAsJsonArray("versions")) {
            JsonObject entry = element.getAsJsonObject();
            if (entry.get("id").getAsString().equals(version)) {
                return json(client, entry.get("url").getAsString()).getAsJsonObject("assetIndex").get("url").getAsString();
            }
        }
        throw new IOException("Unknown Minecraft version " + version);
    }

    private static JsonObject json(HttpClient client, String url) throws IOException, InterruptedException {
        return JsonParser.parseString(new String(get(client, url), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static byte[] get(HttpClient client, String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).build();
        HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + " on " + url);
        }
        return response.body();
    }

    private static String sha1(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
