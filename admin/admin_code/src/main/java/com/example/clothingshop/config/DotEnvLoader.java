package com.example.clothingshop.config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DotEnvLoader {
  private DotEnvLoader() {}

  public static void load() {
    Path cwd = Path.of("").toAbsolutePath();
    for (Path candidate : new Path[] {
        cwd.resolve(".env"),
        cwd.resolve("../.env"),
        cwd.resolve("../../.env")}) {
      if (!Files.isRegularFile(candidate)) continue;
      for (Map.Entry<String, String> entry : read(candidate).entrySet()) {
        String key = entry.getKey();
        if (System.getenv(key) == null
            && System.getProperty(key) == null) {
          System.setProperty(key, entry.getValue());
        }
      }
      return;
    }
  }

  private static Map<String, String> read(Path path) {
    Map<String, String> values = new LinkedHashMap<>();
    try {
      for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
        String trimmed = line.strip();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
        int separator = trimmed.indexOf('=');
        if (separator < 1) continue;
        String key = trimmed.substring(0, separator).strip();
        if (!key.matches("[A-Za-z_][A-Za-z0-9_]*")) continue;
        String value = trimmed.substring(separator + 1).strip();
        if (value.length() >= 2) {
          char first = value.charAt(0);
          char last = value.charAt(value.length() - 1);
          if ((first == '"' && last == '"') || (first == '\'' && last == '\''))
            value = value.substring(1, value.length() - 1);
        }
        values.put(key, value);
      }
    } catch (Exception error) {
      throw new IllegalStateException("Không thể đọc file env: " + path, error);
    }
    return values;
  }
}
