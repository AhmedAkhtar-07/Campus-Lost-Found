package com.lostfound.common;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Minimal .env loader. Reads `backend/.env` (or `.env` from CWD) and pushes
 * each KEY=VALUE pair into System properties so Spring's ${VAR} resolves them.
 * Existing System properties / real env vars are NOT overwritten — they win.
 */
public final class DotenvLoader {
    private DotenvLoader() {}

    public static void load() {
        // Try a few likely locations: project root, backend dir, current dir.
        Path[] candidates = {
            Paths.get(".env"),
            Paths.get("backend/.env"),
            Paths.get("../backend/.env"),
        };
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                loadFile(p);
                return;
            }
        }
    }

    private static void loadFile(Path file) {
        try {
            List<String> lines = Files.readAllLines(file);
            for (String line : lines) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#")) continue;
                int eq = t.indexOf('=');
                if (eq <= 0) continue;
                String key = t.substring(0, eq).trim();
                String value = t.substring(eq + 1).trim();
                // Strip optional surrounding quotes
                if (value.length() >= 2
                    && ((value.startsWith("\"") && value.endsWith("\""))
                     || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                }
                if (System.getenv(key) == null && System.getProperty(key) == null) {
                    System.setProperty(key, value);
                }
            }
        } catch (IOException e) {
            System.err.println("[DotenvLoader] Could not read " + file + ": " + e.getMessage());
        }
    }
}
