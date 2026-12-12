package com.rental.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class AppConfig {
    private static final Properties CFG = load();

    private AppConfig() { }

    private static Properties load() {
        var p = new Properties();
        var file = Path.of("db.properties");
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read db.properties", e);
            }
        }
        return p;
    }

    public static String get(String env, String key, String fallback) {
        String s = System.getenv(env);
        return s == null ? CFG.getProperty(key, fallback) : s;
    }

}
