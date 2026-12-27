package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscShare;
import fr.zazac1.mp3musicdiscs.DiscStorage;
import fr.zazac1.mp3musicdiscs.MusicProtocol;
import java.io.*;
import java.nio.file.*;
import java.util.*;

final class GuideState {
    static final int STEPS = 8;
    private final Properties values = new Properties();
    private final Path folder;

    @com.github.bsideup.jabel.Desugar
    record Pack(Path file, String hash, String status) {}

    GuideState(Path folder) throws IOException {
        this.folder = folder;
        Path file = folder.resolve("guide.properties");
        if (Files.isRegularFile(file)) {
            try (var in = Files.newInputStream(file)) {
                values.load(in);
            } catch (IllegalArgumentException error) {
                throw new IOException("Invalid guide preferences", error);
            }
        }
    }

    int step() {
        try {
            return Math.max(0, Math.min(STEPS, Integer.parseInt(values.getProperty("tutorial", "0"))));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    void step(int step) throws IOException {
        save("tutorial", String.valueOf(Math.max(0, Math.min(STEPS, step))));
    }

    void decide(String hash, String status) throws IOException {
        if (!MusicProtocol.hash(hash) || !fr.zazac1.mp3musicdiscs.Java8.list("installed", "later", "declined").contains(status))
            throw new IllegalArgumentException("Invalid pack choice");
        save("pack." + hash, status);
    }

    private synchronized void save(String key, String value) throws IOException {
        Files.createDirectories(folder);
        Path temp = Files.createTempFile(folder, "guide-", ".part");
        try {
            var next = new Properties();
            next.putAll(values);
            next.setProperty(key, value);
            try (var out = Files.newOutputStream(temp)) {
                next.store(out, "Custom Music Disc");
            }
            DiscStorage.move(temp, folder.resolve("guide.properties"));
            values.putAll(next);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    List<Pack> scan(boolean automatic) throws IOException {
        Path packs = folder.resolve("modpacks");
        if (!Files.isDirectory(packs, LinkOption.NOFOLLOW_LINKS)) return fr.zazac1.mp3musicdiscs.Java8.list();
        var found = new ArrayList<Path>();
        try (var entries = Files.newDirectoryStream(packs)) {
            for (Path path : entries)
                if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                        && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))
                    found.add(path);
        }
        Collections.sort(found);
        Map<String, Pack> unique = new LinkedHashMap<>();
        for (Path path : found) {
            if (Files.size(path) > DiscShare.MAX_BUNDLE) {
                if (!automatic) unique.put(path.toString(), new Pack(path, "", "oversize"));
                continue;
            }
            String hash = MusicProtocol.digest(path);
            String status = values.getProperty("pack." + hash, "new");
            if (!automatic || "new".equals(status) || "later".equals(status))
                unique.putIfAbsent(hash, new Pack(path, hash, status));
        }
        return fr.zazac1.mp3musicdiscs.Java8.listCopy(unique.values());
    }
}
