import com.sun.source.tree.*;
import com.sun.source.util.*;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;

/** One-time, syntax-tree-based migration of shared entity and input call sites. */
public class ShareVersionApis {
    private static final String ACTIONS = "com.cooptest.platform.EntityActions.";
    private static final String INPUT = "com.cooptest.platform.ClientInputs.";
    private static final String CONSTANTS = "com.mojang.blaze3d.platform.InputConstants.";
    private record Edit(int start, int end, String value) {}

    public static void main(String[] args) throws Exception {
        List<Path> paths = new ArrayList<>();
        for (String directory : List.of("src/main/java", "src/gameTest/java")) {
            try (var stream = Files.walk(Path.of(directory))) {
                paths.addAll(stream.filter(path -> path.toString().endsWith(".java")
                        && !path.toString().contains("/platform/")).toList());
            }
        }
        var compiler = ToolProvider.getSystemJavaCompiler();
        try (var manager = compiler.getStandardFileManager(null, null, null)) {
            var task = (JavacTask)compiler.getTask(null, manager, diagnostic -> {}, List.of("--release", "25", "-proc:none"),
                    null, manager.getJavaFileObjectsFromPaths(paths));
            var trees = Trees.instance(task);
            int files = 0, edits = 0;
            for (var unit : task.parse()) {
                Path path = Path.of(unit.getSourceFile().toUri());
                String code = Files.readString(path);
                List<Edit> changes = new ArrayList<>();
                var positions = trees.getSourcePositions();
                new TreePathScanner<Void, Void>() {
                    String source(Tree tree) {
                        return code.substring((int)positions.getStartPosition(unit, tree), (int)positions.getEndPosition(unit, tree));
                    }
                    void replace(Tree tree, String value) {
                        changes.add(new Edit((int)positions.getStartPosition(unit, tree), (int)positions.getEndPosition(unit, tree), value));
                    }
                    String key(ExpressionTree tree) {
                        if (tree instanceof LiteralTree literal && literal.getValue() instanceof Number number) {
                            int code = number.intValue();
                            if (code >= 65 && code <= 90) return CONSTANTS + "KEY_" + (char)code;
                            String name = switch (code) {
                                case 32 -> "SPACE"; case 340 -> "LSHIFT"; case 344 -> "RSHIFT";
                                case 341 -> "LCONTROL"; case 345 -> "RCONTROL"; case 257 -> "RETURN";
                                case 256 -> "ESCAPE"; default -> null;
                            };
                            if (name != null) return CONSTANTS + "KEY_" + name;
                        }
                        return source(tree);
                    }
                    String mouse(ExpressionTree tree) {
                        if (tree instanceof LiteralTree literal && literal.getValue() instanceof Number number) {
                            return switch (number.intValue()) {
                                case 0 -> CONSTANTS + "MOUSE_BUTTON_LEFT";
                                case 1 -> CONSTANTS + "MOUSE_BUTTON_RIGHT";
                                case 2 -> CONSTANTS + "MOUSE_BUTTON_MIDDLE";
                                default -> source(tree);
                            };
                        }
                        return source(tree);
                    }
                    @Override public Void visitImport(ImportTree tree, Void unused) {
                        if (tree.getQualifiedIdentifier().toString().equals("org.lwjgl.glfw.GLFW")) {
                            replace(tree, "");
                            return null;
                        }
                        return super.visitImport(tree, unused);
                    }
                    @Override public Void visitAssignment(AssignmentTree tree, Void unused) {
                        if (tree.getVariable() instanceof MemberSelectTree member && member.getIdentifier().contentEquals("hurtMarked")) {
                            replace(tree, ACTIONS + "motionSync(" + source(member.getExpression()) + ", " + source(tree.getExpression()) + ")");
                            return null;
                        }
                        return super.visitAssignment(tree, unused);
                    }
                    @Override public Void visitMethodInvocation(MethodInvocationTree tree, Void unused) {
                        if (tree.getMethodSelect() instanceof MemberSelectTree member) {
                            var args = tree.getArguments();
                            String method = member.getIdentifier().toString();
                            if (method.equals("setInvulnerable") && args.size() == 1) {
                                replace(tree, ACTIONS + "invulnerable(" + source(member.getExpression()) + ", " + source(args.getFirst()) + ")");
                                return null;
                            }
                            if (method.equals("swing") && !args.isEmpty() && args.getFirst().toString().startsWith("InteractionHand.")) {
                                replace(tree, ACTIONS + "swing(" + source(member.getExpression()) + ", "
                                        + String.join(", ", args.stream().map(this::source).toList()) + ")");
                                return null;
                            }
                            if (member.getExpression().toString().equals("InputConstants") && method.equals("isKeyDown") && args.size() == 2) {
                                replace(tree, INPUT + "keyDown(" + key(args.get(1)) + ")");
                                return null;
                            }
                        }
                        return super.visitMethodInvocation(tree, unused);
                    }
                    @Override public Void visitBinary(BinaryTree tree, Void unused) {
                        if (tree.getKind() == Tree.Kind.EQUAL_TO && tree.getRightOperand() instanceof LiteralTree literal
                                && Integer.valueOf(1).equals(literal.getValue()) && tree.getLeftOperand() instanceof MethodInvocationTree call
                                && call.getMethodSelect() instanceof MemberSelectTree member && member.getExpression().toString().equals("GLFW")) {
                            var args = call.getArguments();
                            if (args.size() == 2 && member.getIdentifier().contentEquals("glfwGetKey")) {
                                replace(tree, INPUT + "keyDown(" + key(args.get(1)) + ")");
                                return null;
                            }
                            if (args.size() == 2 && member.getIdentifier().contentEquals("glfwGetMouseButton")) {
                                replace(tree, INPUT + "mouseDown(" + mouse(args.get(1)) + ")");
                                return null;
                            }
                        }
                        return super.visitBinary(tree, unused);
                    }
                    @Override public Void visitConditionalExpression(ConditionalExpressionTree tree, Void unused) {
                        if (tree.getCondition().toString().equals("code <= 7")) {
                            for (TreePath parent = getCurrentPath(); parent != null; parent = parent.getParentPath()) {
                                if (parent.getLeaf() instanceof MethodTree method) {
                                    for (var parameter : method.getParameters()) {
                                        if (parameter.getType().toString().equals("KeyMapping")) {
                                            replace(tree, INPUT + "down(com.cooptest.platform.KeyBindingHelper.getBoundKeyOf(" + parameter.getName() + "))");
                                            return null;
                                        }
                                    }
                                    break;
                                }
                            }
                        }
                        return super.visitConditionalExpression(tree, unused);
                    }
                    @Override public Void visitNewClass(NewClassTree tree, Void unused) {
                        var args = tree.getArguments();
                        if (tree.getIdentifier().toString().equals("KeyMapping") && args.size() == 4 && args.get(1).toString().equals("Type.KEYSYM")) {
                            replace(tree, "new KeyMapping(" + source(args.get(0)) + ", " + INPUT + "KEYBOARD, "
                                    + key(args.get(2)) + ", " + source(args.get(3)) + ")");
                            return null;
                        }
                        return super.visitNewClass(tree, unused);
                    }
                }.scan(unit, null);
                if (changes.isEmpty()) continue;
                changes.sort(Comparator.comparingInt(Edit::start).reversed());
                StringBuilder output = new StringBuilder(code);
                int previous = code.length();
                for (Edit edit : changes) {
                    if (edit.end() > previous) throw new IllegalStateException("Overlapping edits in " + path);
                    output.replace(edit.start(), edit.end(), edit.value());
                    previous = edit.start();
                }
                Files.writeString(path, output);
                files++;
                edits += changes.size();
            }
            System.out.println("Migrated " + edits + " syntax nodes in " + files + " shared Java files");
        }
    }
}
