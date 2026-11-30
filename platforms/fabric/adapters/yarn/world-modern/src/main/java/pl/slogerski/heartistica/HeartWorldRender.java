package pl.slogerski.heartistica;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

final class HeartWorldRender {
    private static final RenderStateDataKey<Frustum> FRUSTUM = RenderStateDataKey.create(() -> "heartistica:frustum");

    private HeartWorldRender() {}

    static void register(Callback callback) {
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            Frustum frustum = context.frustum();
            context.worldState().setData(FRUSTUM, frustum == null ? null : new Frustum(frustum));
        });
        WorldRenderEvents.END_MAIN.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            callback.render(new Context(context.matrices(), client.gameRenderer.getCamera(),
                    client.getRenderTickCounter().getTickProgress(false), context.worldState().getData(FRUSTUM)));
        });
    }

    @FunctionalInterface interface Callback { void render(Context context); }

    static final class Context {
        private final MatrixStack matrices;
        private final Camera camera;
        private final float tickDelta;
        private final Frustum frustum;
        Context(MatrixStack matrices, Camera camera, float tickDelta, Frustum frustum) {
            this.matrices = matrices;
            this.camera = camera;
            this.tickDelta = tickDelta;
            this.frustum = frustum;
        }
        MatrixStack matrices() { return matrices; }
        Camera camera() { return camera; }
        Vec3d cameraPos() { return HeartCameraPosition.get(camera); }
        float tickDelta() { return tickDelta; }
        boolean isVisible(Box box) { return frustum == null || frustum.isVisible(box); }
    }
}
