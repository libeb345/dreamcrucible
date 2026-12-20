package com.dreamcrucible;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads a mod's shipped language files, which are flat maps of key to text. */
public final class LangFiles {

    private static final Pattern PAIR = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private LangFiles() {
    }

    public static Map<String, String> load(String namespace, String locale) {
        Path path = file(namespace, locale);
        try {
            return parse(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + path, e);
        }
    }

    public static Path file(String namespace, String locale) {
        Path relative = Path.of("src/main/resources/assets", namespace, "lang", locale + ".json");
        // The test task does not run from the project root, so walk up until the source tree shows up.
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(relative);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return relative;
    }

    static Map<String, String> parse(String json) {
        Map<String, String> table = new LinkedHashMap<>();
        Matcher matcher = PAIR.matcher(json);
        while (matcher.find()) {
            table.put(unescape(matcher.group(1)), unescape(matcher.group(2)));
        }
        return table;
    }

    private static String unescape(String text) {
        return text.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
