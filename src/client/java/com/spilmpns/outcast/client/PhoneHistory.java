package com.spilmpns.outcast.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class PhoneHistory {
    private static final int MAX_MESSAGES = 100;
    private static final List<String> MESSAGES = new ArrayList<>();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("outcast-phone-history.txt");

    private PhoneHistory() {}

    public static void load() {
        MESSAGES.clear();
        try {
            if (Files.exists(FILE)) {
                List<String> saved = Files.readAllLines(FILE, StandardCharsets.UTF_8);
                int start = Math.max(0, saved.size() - MAX_MESSAGES);
                MESSAGES.addAll(saved.subList(start, saved.size()));
            }
        } catch (IOException exception) {
            System.err.println("[OUTCAST] Could not load phone history: " + exception.getMessage());
        }
    }

    public static void add(String message) {
        MESSAGES.add(message);
        while (MESSAGES.size() > MAX_MESSAGES) {
            MESSAGES.remove(0);
        }
        save();
    }

    public static List<String> getMessages() {
        return Collections.unmodifiableList(new ArrayList<>(MESSAGES));
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.write(FILE, MESSAGES, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            System.err.println("[OUTCAST] Could not save phone history: " + exception.getMessage());
        }
    }
}