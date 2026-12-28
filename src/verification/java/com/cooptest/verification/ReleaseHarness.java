package com.cooptest.verification;

import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

public final class ReleaseHarness {
    public static void main(String[] args) throws Exception {
        require(args.length == 5, "Expected artifact, Minecraft, PAL, report and exact mod version");
        Path artifact = Path.of(args[0]);
        String target = args[1], pal = args[2];
        String expectedVersion = args[4];
        require(expectedVersion.endsWith("+mc" + target), "Expected version does not match the Minecraft target");
        var checks = new ArrayList<String>();
        try (var jar = new JarFile(artifact.toFile())) {
            var names = jar.stream().map(entry -> entry.getName()).toList();
            require(names.stream().noneMatch(name -> name.startsWith("net/fabricmc/") || name.equals("fabric.mod.json")), "Fabric adapter/metadata leaked into release");
            require(names.stream().noneMatch(name -> name.contains("coopmoves_tests") || name.startsWith("com/cooptest/gametest/")), "Development test content leaked into release");
            require(names.stream().noneMatch(name -> name.endsWith(".MP3") || name.startsWith("assets/") && name.contains(" ")), "Invalid asset path in release");
            checks.add("No Fabric loader/API adapter classes, test mod or invalid asset paths");
            String metadata = read(jar, "META-INF/neoforge.mods.toml");
            require(metadata.contains("version = \"" + expectedVersion + "\""), "Wrong mod version");
            require(metadata.contains("versionRange = \"[" + target + "]\""), "Wrong Minecraft dependency");
            require(metadata.contains("versionRange = \"[" + pal + "]\""), "Wrong PAL dependency");
            require(!metadata.contains("${"), "Unexpanded metadata property");
            checks.add("Exact Minecraft/PAL metadata and expanded mod version");
            for (String feature : List.of("blackflash/BlackFlashHandler", "blackflash/BlackFlashTodo", "bros/BrosHandler",
                    "spin/HandSpinHandler", "meme/SpinYeetHandler", "HighFivePassHandler", "DapFlair", "DuoPoseHandler",
                    "PactHandler", "RallyBeaconHandler", "BlackHoodHandler", "CuffHandler",
                    "highfive/HighFiveShakeHandler", "highfive/client/HighFiveShakeClientHandler",
                    "slap/SlapBuryHandler", "slap/client/SlapBuryClient")) {
                require(jar.getJarEntry("com/cooptest/" + feature + ".class") != null, "Missing feature " + feature);
            }
            checks.add("New upstream feature implementations packaged");
            var entityActions = bytecode(jar, "com/cooptest/platform/EntityActions.class");
            boolean modern = target.equals("26.3");
            require(entityActions.methods.stream().filter(method -> method.name.equals("motionSync"))
                    .flatMap(method -> java.util.stream.StreamSupport.stream(method.instructions.spliterator(), false))
                    .anyMatch(node -> node instanceof FieldInsnNode field && field.name.equals(modern ? "syncVelocity" : "hurtMarked")),
                    "Wrong entity API overlay packaged");
            var inputs = bytecode(jar, "com/cooptest/platform/ClientInputs.class");
            require(inputs.methods.stream().flatMap(method -> java.util.stream.StreamSupport.stream(method.instructions.spliterator(), false))
                    .anyMatch(node -> node instanceof MethodInsnNode call
                            && call.owner.equals(modern ? "org/lwjgl/sdl/SDLMouse" : "org/lwjgl/glfw/GLFW")),
                    "Wrong input backend packaged");
            require(read(jar, "assets/testcoop/shaders/core/impact_entity.fsh").contains("layout(location = 6)") == modern,
                    "Wrong shader interface overlay packaged");
            checks.add("Selected version's entity/input/shader adapters packaged");
            for (String effect : List.of("cooptest_bf_chrome", "cooptest_bf_grade", "cooptest_chroma", "cooptest_radialblur")) {
                require(jar.getJarEntry("assets/testcoop/post_effect/" + effect + ".json") != null, "Missing post effect " + effect);
            }
            require(jar.getJarEntry("assets/testcoop/items/black_hood.json") != null, "Missing modern hood item model");
            for (String recording : List.of("clean_dap", "dap_follow")) {
                require(jar.getJarEntry("assets/testcoop/sounds/" + recording + ".ogg") != null, "Missing modern official recording " + recording);
            }
            checks.add("Post effects and modern item model packaged");
        }
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(Files.readAllBytes(artifact)));
        Path report = Path.of(args[3]);
        Files.createDirectories(report.getParent());
        Files.writeString(report, new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                "artifact", artifact.toString(), "minecraft", target, "pal", pal, "sha512", hash, "version", expectedVersion,
                "checks", checks, "fullGameplayParityCertified", false)) + "\n");
        System.out.println("Release packaging checks passed: " + checks.size() + "; SHA-512 " + hash);
    }

    private static String read(JarFile jar, String name) throws Exception {
        var entry = jar.getJarEntry(name);
        require(entry != null, "Missing JAR entry " + name);
        try (var input = jar.getInputStream(entry)) { return new String(input.readAllBytes(), StandardCharsets.UTF_8); }
    }
    private static ClassNode bytecode(JarFile jar, String name) throws Exception {
        try (var input = jar.getInputStream(jar.getJarEntry(name))) {
            var node = new ClassNode();
            new ClassReader(input).accept(node, 0);
            return node;
        }
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private ReleaseHarness() {}
}
