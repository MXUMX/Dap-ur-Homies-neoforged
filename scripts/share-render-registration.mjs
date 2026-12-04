import { readFileSync, writeFileSync } from 'node:fs';

const pipelineFiles = ['client/CoopImpactRenderType.java', 'client/render/EffectRenderTypes.java',
    'client/render/GuiEffects.java', 'client/render/ImpactComposite.java'];
for (const root of ['src/main/java/com/cooptest', 'src/versions/26.3/java/com/cooptest']) {
    for (const file of pipelineFiles) migrate(`${root}/${file}`);
}
migrate('src/versions/26.1.2/java/com/cooptest/client/render/GuiEffects.java');
function migrate(file) {
    let code = readFileSync(file, 'utf8');
    code = code.replace('import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;', 'import java.util.function.Consumer;')
        .replace('register(RegisterRenderPipelinesEvent event)', 'register(Consumer<RenderPipeline> registrar)')
        .replaceAll('event.registerPipeline(', 'registrar.accept(');
    writeFileSync(file, code);
}
for (const root of ['src/main/java/com/cooptest', 'src/versions/26.1.2/java/com/cooptest', 'src/versions/26.3/java/com/cooptest']) {
    const file = `${root}/client/ShaderpackImpactFrames.java`;
    let code = readFileSync(file, 'utf8');
    code = code.replace('import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;\n', '');
    const older = root.includes('26.1.2');
    code = code.replace(/public static void register\(RegisterPictureInPictureRenderersEvent event\) \{\s*event.register\(Frame.class, Renderer::new\);\s*\}/,
        older ? 'public static PictureInPictureRenderer<Frame> createRenderer(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers) {\n        return new Renderer(buffers);\n    }'
            : 'public static PictureInPictureRenderer<Frame> createRenderer() {\n        return new Renderer();\n    }');
    code = code.replace('context.submitPictureInPictureRenderState(', 'com.cooptest.platform.GuiSubmission.picture(context, ')
        .replaceAll('context.peekScissorStack()', 'com.cooptest.platform.GuiSubmission.scissor(context)');
    writeFileSync(file, code);
}
for (const file of ['src/main/java/com/cooptest/client/render/GuiEffects.java',
    'src/versions/26.1.2/java/com/cooptest/client/render/GuiEffects.java', 'src/versions/26.3/java/com/cooptest/client/render/GuiEffects.java']) {
    const code = readFileSync(file, 'utf8').replaceAll('context.peekScissorStack()', 'com.cooptest.platform.GuiSubmission.scissor(context)')
        .replaceAll('context.submitGuiElementRenderState(', 'com.cooptest.platform.GuiSubmission.element(context, ');
    writeFileSync(file, code);
}
for (const file of ['src/main/java/com/cooptest/mixin/PlayerModelMixin.java',
    'src/main/java/com/cooptest/mixin/client/PlayerEntityRendererMixin.java',
    'src/versions/26.3/java/com/cooptest/mixin/client/PlayerEntityRendererMixin.java',
    'src/main/java/com/cooptest/mixin/client/impactframemixin/LivingEntityRendererMixin.java']) {
    writeFileSync(file, readFileSync(file, 'utf8').replaceAll('state.getRenderData(', 'com.cooptest.platform.RenderData.get(state, '));
}
