package com.spilmpns.outcast.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

public final class PhoneHistory {
    private static final int MAX_POSTS = 300;
    private static final List<Post> POSTS = new ArrayList<>();
    private static Path file;

    private PhoneHistory() {}

    public record Post(String author, String message, long createdAt, String photoFile) {}

    public static synchronized void load(Path worldDirectory) {
        POSTS.clear();
        file = worldDirectory.resolve("social-feed.txt");
        try {
            Files.createDirectories(worldDirectory);
            if (!Files.exists(file)) return;
            int lineNumber = 0;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                lineNumber++;
                try {
                    String[] parts = line.split("\t", -1);
                    // Read files created by the previous buggy writer, which stored the two
                    // characters backslash+t instead of an actual tab separator.
                    if (parts.length != 4) parts = line.split("\\\\t", -1);
                    if (parts.length == 1) {
                        addLoaded("Житель", line, System.currentTimeMillis(), "");
                    } else if (parts.length == 4) {
                        String author = decode(parts[0]);
                        String message = decode(parts[1]);
                        long time = Long.parseLong(parts[2]);
                        String photo = decode(parts[3]);
                        addLoaded(author, message, time, photo);
                    } else {
                        System.err.println("[OUTCAST] Skipping malformed social-feed line " + lineNumber);
                    }
                } catch (RuntimeException exception) {
                    // One damaged entry must not hide every later saved post.
                    System.err.println("[OUTCAST] Skipping damaged social-feed line " + lineNumber
                        + ": " + exception.getMessage());
                }
            }
        } catch (Exception exception) {
            System.err.println("[OUTCAST] Could not load world social feed: " + exception.getMessage());
        }
    }

    public static synchronized void clear() {
        POSTS.clear();
        file = null;
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static void addLoaded(String author, String message, long time, String photo) {
        POSTS.add(new Post(author, message, time, photo));
        while (POSTS.size() > MAX_POSTS) POSTS.remove(0);
    }

    public static synchronized void add(String message) {
        String author = "Житель";
        String body = message;
        if (message.startsWith("[") && message.contains("]")) {
            int end = message.indexOf(']');
            author = message.substring(1, end).replace("Снимает / ", "").trim();
            body = message.substring(end + 1).trim();
        }
        add(author, body);
    }

    public static synchronized void add(String author, String message) {
        addPost(author, message, "");
    }

    public static synchronized void addPhoto(String author, String message, String photoFile) {
        addPost(author, message, photoFile);
    }

    private static void ensureStorageLoaded() {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return;
        if (client.isInSingleplayer() && client.getServer() == null) return;
        Path expectedDirectory = WorldPhoneStorage.directoryFor(client);
        if (file == null || !expectedDirectory.equals(file.getParent())) {
            load(expectedDirectory);
        }
    }

    private static void addPost(String author, String message, String photoFile) {
        ensureStorageLoaded();
        POSTS.add(new Post(author, message, System.currentTimeMillis(), photoFile));
        while (POSTS.size() > MAX_POSTS) POSTS.remove(0);
        save();
    }

    public static synchronized List<Post> getPosts() {
        return Collections.unmodifiableList(new ArrayList<>(POSTS));
    }

    public static synchronized List<String> getMessages() {
        List<String> result = new ArrayList<>();
        for (Post post : POSTS) result.add("[" + post.author() + "] " + post.message());
        return Collections.unmodifiableList(result);
    }

    private static void save() {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            List<String> lines = new ArrayList<>();
            for (Post post : POSTS) {
                lines.add(encode(post.author()) + "\t" + encode(post.message()) + "\t"
                    + post.createdAt() + "\t" + encode(post.photoFile()));
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            System.err.println("[OUTCAST] Could not save world social feed: " + exception.getMessage());
        }
    }
}
