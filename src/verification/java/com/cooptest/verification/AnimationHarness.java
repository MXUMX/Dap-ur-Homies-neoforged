package com.cooptest.verification;

import com.zigythebird.playeranimcore.loading.UniversalAnimLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

public final class AnimationHarness {
    public static void main(String[] args) throws Exception {
        Path resources = Path.of("src/main/resources/assets/testcoop");
        Set<String> names = new HashSet<>();
        int files = 0;
        try (var paths = Files.list(resources.resolve("player_animations"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                try (var input = Files.newInputStream(path)) {
                    var animations = UniversalAnimLoader.loadAnimations(input);
                    if (animations.isEmpty()) throw new AssertionError("No animations in " + path);
                    for (String name : animations.keySet()) {
                        if (!names.add(name)) throw new AssertionError("Duplicate animation name: " + name);
                    }
                    files++;
                } catch (Throwable failure) {
                    throw new AssertionError("PAL could not parse " + path, failure);
                }
            }
        }
        String source = Files.readString(Path.of("src/main/java/com/cooptest/client/CoopAnimationHandler.java"));
        var constants = Pattern.compile("[A-Z_]+_ANIM = Identifier.fromNamespaceAndPath\\(\"testcoop\", \"([^\"]+)\"\\)").matcher(source);
        int references = 0;
        while (constants.find()) {
            String name = constants.group(1);
            if (!names.contains(name)) throw new AssertionError("Missing player animation: " + name);
            references++;
        }
        System.out.println("PAL parsed " + files + " files, " + names.size() + " animations; " + references + " references resolved");
    }
}
