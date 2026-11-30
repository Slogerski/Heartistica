package pl.slogerski.heartistica;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4fc;

final class OfficialWorldRender {
    private static Buffers renderBuffers;

    private OfficialWorldRender() {}

    static void register(Callback callback) {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> closeBuffers());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> closeBuffers());
        LevelRenderEvents.AFTER_TRANSLUCENT_TERRAIN.register(raw -> {
            Context context = new Context(raw.poseStack(), raw.gameRenderer().getMainCamera(), Minecraft.getInstance());
            try {
                callback.render(context);
            } finally {
                context.finish();
            }
        });
    }

    private static void closeBuffers() {
        if (renderBuffers == null) return;
        renderBuffers.heartStorage.close();
        renderBuffers.textStorage.close();
        renderBuffers = null;
    }

    private static final class Buffers {
        private final ByteBufferBuilder heartStorage = new ByteBufferBuilder(16_384);
        private final ByteBufferBuilder textStorage = new ByteBufferBuilder(8_192);
        private final MultiBufferSource.BufferSource hearts = MultiBufferSource.immediate(heartStorage);
        private final MultiBufferSource.BufferSource text = MultiBufferSource.immediate(textStorage);
    }

    @FunctionalInterface interface Callback { void render(Context context); }
    @FunctionalInterface interface Geometry { void draw(Matrix4fc matrix, VertexConsumer vertices); }
    static final class Context {
        private final PoseStack pose; private final Camera camera;
        private final Minecraft minecraft;
        private Buffers usedBuffers;
        Context(PoseStack pose, Camera camera, Minecraft minecraft) {
            this.pose = pose; this.camera = camera; this.minecraft = minecraft;
        }
        PoseStack pose() { return pose; }
        Camera camera() { return camera; }
        float partialTick() { return minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false); }
        private Buffers buffers() {
            if (renderBuffers == null) renderBuffers = new Buffers();
            usedBuffers = renderBuffers;
            return usedBuffers;
        }
        void geometry(RenderType layer, Geometry geometry) {
            geometry.draw(pose.last().pose(), buffers().hearts.getBuffer(layer));
        }
        void text(Component text, float x, int color, int light) {
            minecraft.font.drawInBatch(text.getVisualOrderText(), x, 0, color, true, pose.last().pose(),
                    buffers().text, Font.DisplayMode.NORMAL, 0, light);
        }
        private void finish() {
            if (usedBuffers == null) return;
            usedBuffers.text.endBatch();
            usedBuffers.hearts.endBatch();
        }
    }
}
