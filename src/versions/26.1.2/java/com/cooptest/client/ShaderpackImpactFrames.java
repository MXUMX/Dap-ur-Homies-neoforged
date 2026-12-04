package com.cooptest.client;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.cooptest.client.render.ImpactComposite;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

/** Composites isolated entity silhouettes after the world's shaderpack pass. */
public final class ShaderpackImpactFrames {
    public static PictureInPictureRenderer<Frame> createRenderer(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers) {
        return new Renderer(buffers);
    }

    public static void render(GuiGraphicsExtractor context, float partialTick) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null || !CoopClientSettings.get().impactFramesEnabled) return;
        var effect = ImpactComposite.capture();
        var camera = com.cooptest.platform.ClientAccess.camera(client);
        var dispatcher = client.getEntityRenderDispatcher();
        List<EntityRenderState> entities = new ArrayList<>();
        boolean firstPerson = client.options.getCameraType().isFirstPerson();
        for (var entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity) || entity.isInvisible()
                    || firstPerson && entity == camera.entity() || entity.distanceToSqr(camera.position()) > 4096) continue;
            EntityRenderState state = dispatcher.extractEntity(entity, partialTick);
            state.lightCoords = 15728880;
            state.nameTag = null;
            state.scoreText = null;
            state.shadowPieces.clear();
            state.displayFireAnimation = false;
            state.outlineColor = 0;
            entities.add(state);
        }
        int background = switch (CoopImpactHandler.currentFrameType) {
            case WHITE -> 0xFFFFFFFF;
            case RED -> 0xFFFF0000;
            case CYAN -> 0xFF00FFFF;
            case BLACK, INVERT -> 0xFF000000;
        };
        context.fill(0, 0, context.guiWidth(), context.guiHeight(), background);
        com.cooptest.platform.GuiSubmission.picture(context, new Frame(entities, camera.position(),
                new Quaternionf(camera.rotation()), camera.getFov(), 0, 0, context.guiWidth(), context.guiHeight(),
                com.cooptest.platform.GuiSubmission.scissor(context), new ScreenRectangle(0, 0, context.guiWidth(), context.guiHeight()),
                background, effect));
    }

    public record Frame(List<EntityRenderState> entities, Vec3 cameraPosition, Quaternionfc cameraRotation,
                        float fov, int x0, int y0, int x1, int y1, ScreenRectangle scissorArea,
                        ScreenRectangle bounds, int background, ImpactComposite.Effect effect) implements PictureInPictureRenderState {
        public Frame { entities = List.copyOf(entities); cameraRotation = new Quaternionf(cameraRotation); }
        @Override public float scale() { return 1; }
    }

    private static final class Renderer extends PictureInPictureRenderer<Frame> {
        private final Projection projection = new Projection();
        private final ProjectionMatrixBuffer projectionBuffer = new ProjectionMatrixBuffer("Coop Moves impact entities");
        private Renderer(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers) { super(buffers); }
        @Override public Class<Frame> getRenderStateClass() { return Frame.class; }

        @Override protected void renderToTexture(Frame frame, PoseStack matrices) {
            var features = Minecraft.getInstance().gameRenderer.getFeatureRenderDispatcher();
            var collector = features.getSubmitNodeStorage();
            projection.setupPerspective(.05f, 128, frame.fov(), frame.x1() - frame.x0(), frame.y1() - frame.y0());
            RenderSystem.setProjectionMatrix(projectionBuffer.getBuffer(projection), ProjectionType.PERSPECTIVE);
            RenderSystem.getModelViewStack().pushMatrix();
            try {
            RenderSystem.getModelViewStack().identity();
            matrices.last().pose().identity();
            matrices.last().normal().identity();
            matrices.mulPose(frame.cameraRotation().conjugate(new Quaternionf()));
            var camera = new CameraRenderState();
            camera.pos = frame.cameraPosition();
            camera.orientation = new Quaternionf(frame.cameraRotation());
            var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            for (var state : frame.entities()) {
                dispatcher.submit(state, camera, state.x - frame.cameraPosition().x,
                        state.y - frame.cameraPosition().y, state.z - frame.cameraPosition().z, matrices, collector);
            }
            features.renderAllFeatures();
            } finally {
                RenderSystem.getModelViewStack().popMatrix();
            }
        }

        @Override protected String getTextureLabel() { return "coopmoves_impact_entities"; }
        @Override public void close() { projectionBuffer.close(); super.close(); }
    }
    private ShaderpackImpactFrames() {}
}
