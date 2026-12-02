package fr.zazac1.mp3musicdiscs;

import com.google.gson.GsonBuilder;

import java.nio.file.*;
import java.util.*;

public final class QaEvidence {
    public static final Path ROOT = java.nio.file.Paths.get(System.getProperty("cmd.qa.root"));
    public static final String ROLE = System.getProperty("cmd.qa.role", "server");
    public static final List<Map<String, Object>> RESULTS = new ArrayList<>();

    public static void record(String id, boolean ok, String expected, Object observed) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("case", id);
        entry.put("status", ok ? "PASS" : "FAIL");
        entry.put("expected", expected);
        entry.put("observed", observed == null ? "null" :
                observed instanceof CharSequence || observed instanceof Number || observed instanceof Boolean
                    || observed instanceof Map || observed instanceof Collection || observed.getClass().isArray()
                    ? observed : observed.toString());
        RESULTS.add(entry);
        save();
        System.out.println("[CMD QA] " + id + " " + entry.get("status"));
    }

    public static void save() {
        try {
            Files.createDirectories(ROOT);
            fr.zazac1.mp3musicdiscs.Java8.writeString(
                    ROOT.resolve(ROLE + "-results.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(RESULTS));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static Object field(Object object, String name) throws Exception {
        for (Class<?> cls = object.getClass(); cls != null; cls = cls.getSuperclass()) {
            try {
                var field = cls.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(object);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }
}
