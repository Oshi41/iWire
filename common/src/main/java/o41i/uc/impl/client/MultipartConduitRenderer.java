package o41i.uc.impl.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import o41i.uc.api.API;
import o41i.uc.impl.block.MultipartConduitBlockEntity;
import o41i.uc.platform.Services;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders each registered type as independently colored core and six possible
 * pipe arms. Global registry slots keep adjacent blocks' pipe ends aligned.
 */
@OnlyIn(Dist.CLIENT)
public class MultipartConduitRenderer implements BlockEntityRenderer<MultipartConduitBlockEntity> {
    private static final RenderType PIPES = RenderType.entityCutoutNoCull(
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png"));

    public MultipartConduitRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MultipartConduitBlockEntity be, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light, int overlay) {
        List<ResourceLocation> ids = new ArrayList<>(Services.PLATFORM.createRegistry(API.REGISTRIES.CONDUIT_TYPES_REGISTRY_KEY).keySet());
        // Missing optional mods must not erase saved conduit parts.
        for (ResourceLocation id : be.parts().types()) if (!ids.contains(id)) ids.add(id);
        ids.sort(ResourceLocation::compareTo);
        if (ids.isEmpty()) return;

        int grid = (int) Math.ceil(Math.sqrt(ids.size()));
        float radius = Math.min(0.10f, 0.20f / grid);
        VertexConsumer vertices = buffers.getBuffer(PIPES);
        PoseStack.Pose pose = stack.last();
        for (int i = 0; i < ids.size(); i++) {
            ResourceLocation id = ids.get(i);
            if (!be.parts().contains(id)) continue;
            // Stable x/z placement is based on all registered IDs, not this block's subset.
            float cx = .2f + .6f * ((i % grid) + .5f) / grid;
            float cy = .5f;
            float cz = .2f + .6f * ((i / grid) + .5f) / grid;
            int color = be.parts().color(id, Services.PLATFORM.createRegistry(API.REGISTRIES.CONDUIT_TYPES_REGISTRY_KEY));
            cuboid(vertices, pose, cx - radius, cy - radius, cz - radius,
                    cx + radius, cy + radius, cz + radius, color, light, overlay);
            for (Direction side : Direction.values()) {
                if (!be.parts().isConnected(id, side)) continue;
                switch (side) {
                    case DOWN -> cuboid(vertices, pose, cx - radius, 0, cz - radius,
                            cx + radius, cy, cz + radius, color, light, overlay);
                    case UP -> cuboid(vertices, pose, cx - radius, cy, cz - radius,
                            cx + radius, 1, cz + radius, color, light, overlay);
                    case NORTH -> cuboid(vertices, pose, cx - radius, cy - radius, 0,
                            cx + radius, cy + radius, cz, color, light, overlay);
                    case SOUTH -> cuboid(vertices, pose, cx - radius, cy - radius, cz,
                            cx + radius, cy + radius, 1, color, light, overlay);
                    case WEST -> cuboid(vertices, pose, 0, cy - radius, cz - radius,
                            cx, cy + radius, cz + radius, color, light, overlay);
                    case EAST -> cuboid(vertices, pose, cx, cy - radius, cz - radius,
                            1, cy + radius, cz + radius, color, light, overlay);
                }
            }
        }
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             int color, int light, int overlay, float nx, float ny, float nz) {
        vertex(out, pose, x0, y0, z0, color, light, overlay, 0, 0, nx, ny, nz);
        vertex(out, pose, x1, y1, z1, color, light, overlay, 0, 1, nx, ny, nz);
        vertex(out, pose, x2, y2, z2, color, light, overlay, 1, 1, nx, ny, nz);
        vertex(out, pose, x3, y3, z3, color, light, overlay, 1, 0, nx, ny, nz);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose,
                               float x, float y, float z, int color, int light, int overlay,
                               float u, float v, float nx, float ny, float nz) {
        out.addVertex(pose.pose(), x, y, z)
                .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, 255)
                .setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void cuboid(VertexConsumer out, PoseStack.Pose pose,
                               float x0, float y0, float z0, float x1, float y1, float z1,
                               int color, int light, int overlay) {
        // Winding follows exterior-facing normals. Double sided render tolerates mixed winding.
        quad(out, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color, light, overlay, -1, 0, 0);
        quad(out, pose, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, color, light, overlay, 1, 0, 0);
        quad(out, pose, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, color, light, overlay, 0, -1, 0);
        quad(out, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, color, light, overlay, 0, 1, 0);
        quad(out, pose, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, color, light, overlay, 0, 0, -1);
        quad(out, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color, light, overlay, 0, 0, 1);
    }
}
