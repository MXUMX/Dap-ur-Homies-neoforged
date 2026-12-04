package com.cooptest.verification;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.renderer.PostChainConfig;

public final class PostEffectHarness {
    public static void main(String[] arguments) throws Exception {
        Path root = Path.of("src/main/resources/assets/testcoop/post_effect");
        int checked = 0;
        try (var paths = Files.list(root)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                var json = JsonParser.parseString(Files.readString(path));
                PostChainConfig.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                for (var pass : json.getAsJsonObject().getAsJsonArray("passes")) {
                    String shader = pass.getAsJsonObject().get("fragment_shader").getAsString();
                    if (shader.startsWith("testcoop:")) {
                        Path fragment = Path.of("src/main/resources/assets/testcoop/shaders/" + shader.substring(9) + ".fsh");
                        String source = Files.readString(fragment);
                        if (!source.startsWith("#version 330") || source.contains("DiffuseSampler")) {
                            throw new AssertionError("Unmigrated fragment shader: " + fragment);
                        }
                    }
                }
                checked++;
            }
        }
        if (checked != 4) throw new AssertionError("Expected chroma, radial blur, Black Flash chrome and grade");
        System.out.println("Minecraft post-effect codec checks passed: " + checked);
    }
}
