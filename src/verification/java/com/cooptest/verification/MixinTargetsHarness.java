package com.cooptest.verification;

import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

/** Checks configured mixin member selectors against the actual development Minecraft bytecode. */
public final class MixinTargetsHarness {
    private static final Map<String, ClassNode> CLASSES = new HashMap<>();
    private static final List<String> FAILURES = new ArrayList<>();
    private static int checked;

    public static void main(String[] arguments) throws Exception {
        var config = JsonParser.parseString(Files.readString(Path.of("src/main/resources/coopmod.mixins.json"))).getAsJsonObject();
        String prefix = config.get("package").getAsString().replace('.', '/') + "/";
        for (String side : List.of("mixins", "client", "server")) {
            for (var entry : config.getAsJsonArray(side)) {
                String name = prefix + entry.getAsString().replace('.', '/');
                var mixin = new ClassNode();
                Path classes = arguments.length == 0 ? Path.of("build/classes/java/main") : Path.of(arguments[0]);
                new ClassReader(Files.readAllBytes(classes.resolve(name + ".class"))).accept(mixin, 0);
                AnnotationNode definition = annotation(mixin, "Lorg/spongepowered/asm/mixin/Mixin;");
                List<String> targets = new ArrayList<>();
                for (Object target : list(value(definition, "value"))) targets.add(((Type)target).getInternalName());
                for (Object target : list(value(definition, "targets"))) targets.add(target.toString().replace('.', '/'));
                for (String target : targets) check(name, mixin, target);
            }
        }
        for (String failure : FAILURES) System.err.println(failure);
        System.out.println("Checked configured mixin targets: " + checked + "; failures: " + FAILURES.size());
        if (!FAILURES.isEmpty()) throw new AssertionError("Unported mixin members remain");
    }

    private static void check(String name, ClassNode mixin, String target) throws Exception {
        ClassNode type = read(target);
        if (type == null) {
            if (annotation(mixin, "Lorg/spongepowered/asm/mixin/Pseudo;") != null) {
                System.out.println("Optional absent mixin target: " + target);
            } else FAILURES.add(name + ": missing target class " + target);
            return;
        }
        checked++;
        for (var field : mixin.fields) {
            for (var annotation : annotations(field.visibleAnnotations, field.invisibleAnnotations)) {
                if (annotation.desc.equals("Lorg/spongepowered/asm/mixin/Shadow;")
                        && type.fields.stream().noneMatch(f -> f.name.equals(field.name) && f.desc.equals(field.desc))) {
                    FAILURES.add(name + ": missing shadow field " + target + "." + field.name + field.desc);
                }
            }
        }
        for (var method : mixin.methods) {
            for (var annotation : annotations(method.visibleAnnotations, method.invisibleAnnotations)) {
                if (annotation.desc.equals("Lorg/spongepowered/asm/mixin/Shadow;")) {
                    if (!hasMethod(type, method.name, method.desc)) FAILURES.add(name + ": missing shadow method " + method.name + method.desc);
                }
                for (Object selector : list(value(annotation, "method"))) {
                    String selection = selector.toString();
                    int descriptor = selection.indexOf('(');
                    String member = descriptor < 0 ? selection : selection.substring(0, descriptor);
                    String signature = descriptor < 0 ? null : selection.substring(descriptor);
                    if (type.methods.stream().noneMatch(m -> m.name.equals(member) && (signature == null || m.desc.equals(signature)))) {
                        FAILURES.add(name + ": missing injection method " + target + "." + selection);
                    }
                }
                for (Object at : list(value(annotation, "at"))) {
                    if (!(at instanceof AnnotationNode point)) continue;
                    Object selector = value(point, "target");
                    if (selector == null || !selector.toString().startsWith("L")) continue;
                    String selection = selector.toString();
                    int semicolon = selection.indexOf(';'), descriptor = selection.indexOf('(', semicolon);
                    if (semicolon < 0 || descriptor < 0) continue;
                    String owner = selection.substring(1, semicolon), member = selection.substring(semicolon + 1, descriptor);
                    ClassNode invoked = read(owner);
                    if (invoked != null && !hasMethod(invoked, member, selection.substring(descriptor))) {
                        FAILURES.add(name + ": missing invoked member " + selection);
                    }
                }
            }
        }
    }

    private static boolean hasField(ClassNode type, String name, String descriptor) throws Exception {
        if (type.fields.stream().anyMatch(f -> f.name.equals(name) && f.desc.equals(descriptor))) return true;
        ClassNode parent = type.superName == null ? null : read(type.superName);
        return parent != null && hasField(parent, name, descriptor);
    }

    private static boolean hasMethod(ClassNode type, String name, String descriptor) throws Exception {
        if (type.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals(descriptor))) return true;
        ClassNode parent = type.superName == null ? null : read(type.superName);
        return parent != null && hasMethod(parent, name, descriptor);
    }

    private static ClassNode read(String name) throws Exception {
        if (CLASSES.containsKey(name)) return CLASSES.get(name);
        try (InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream(name + ".class")) {
            if (input == null) return null;
            var node = new ClassNode();
            new ClassReader(input).accept(node, 0);
            CLASSES.put(name, node);
            return node;
        }
    }

    private static AnnotationNode annotation(ClassNode node, String descriptor) {
        return annotations(node.visibleAnnotations, node.invisibleAnnotations).stream()
                .filter(a -> a.desc.equals(descriptor)).findFirst().orElse(null);
    }
    private static List<AnnotationNode> annotations(List<AnnotationNode> visible, List<AnnotationNode> invisible) {
        var result = new ArrayList<AnnotationNode>();
        if (visible != null) result.addAll(visible);
        if (invisible != null) result.addAll(invisible);
        return result;
    }
    private static Object value(AnnotationNode annotation, String key) {
        if (annotation == null || annotation.values == null) return null;
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(key)) return annotation.values.get(i + 1);
        }
        return null;
    }
    private static List<?> list(Object value) {
        return value == null ? List.of() : value instanceof List<?> list ? list : List.of(value);
    }
}
