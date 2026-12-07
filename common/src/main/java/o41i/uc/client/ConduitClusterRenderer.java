package o41i.uc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import o41i.uc.Constants;
import o41i.uc.api.Api;
import o41i.uc.api.block.ConduitLayout;
import o41i.uc.api.blockentity.ConduitBlockEntity;

/** Renders every installed registry type; no finite blockstate variant list is required. */
public final class ConduitClusterRenderer implements BlockEntityRenderer<ConduitBlockEntity> {
    @Override public void render(ConduitBlockEntity host, float partialTick, PoseStack poses,
                                 MultiBufferSource buffers, int light, int overlay) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var vertices = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        for (var entry : ConduitLayout.boxes(host.getLevel(), host.getBlockPos(), host.types()).entrySet()) {
            var id = entry.getKey();
            String builtinTexture = null;
            if (id.getNamespace().equals(Constants.MOD_ID)) {
                builtinTexture = switch (id.getPath()) {
                    case "items" -> "block/item_conduit";
                    case "fluids" -> "block/fluid_conduit";
                    case "energy", "heat", "chemical", "essence", "mana", "ae2", "rs" ->
                            "block/" + id.getPath() + "_conduit";
                    default -> null;
                };
            }
            var kind = Api.CONDUIT_TYPES_REGISTRY.get(id);
            int color = builtinTexture != null ? 0xFFFFFF : kind == null ? 0x808080 : kind.color();
            var sprite = atlas.apply(builtinTexture == null
                    ? ResourceLocation.withDefaultNamespace("block/white_concrete")
                    : ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, builtinTexture));
            for (AABB box : entry.getValue()) cube(vertices, poses.last(), sprite, box, color, light, overlay);
        }
    }

    private static void cube(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite,
                             AABB box, int color, int light, int overlay) {
        float x = (float) box.minX, X = (float) box.maxX;
        float y = (float) box.minY, Y = (float) box.maxY;
        float z = (float) box.minZ, Z = (float) box.maxZ;
        face(out, pose, sprite, color, light, overlay, 0, 0, -1, x,y,z, x,Y,z, X,Y,z, X,y,z);
        face(out, pose, sprite, color, light, overlay, 0, 0, 1, X,y,Z, X,Y,Z, x,Y,Z, x,y,Z);
        face(out, pose, sprite, color, light, overlay, -1, 0, 0, x,y,Z, x,Y,Z, x,Y,z, x,y,z);
        face(out, pose, sprite, color, light, overlay, 1, 0, 0, X,y,z, X,Y,z, X,Y,Z, X,y,Z);
        face(out, pose, sprite, color, light, overlay, 0, -1, 0, x,y,Z, x,y,z, X,y,z, X,y,Z);
        face(out, pose, sprite, color, light, overlay, 0, 1, 0, x,Y,z, x,Y,Z, X,Y,Z, X,Y,z);
    }

    private static void face(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite,
                             int color, int light, int overlay, float nx, float ny, float nz, float... xyz) {
        for (int i = 0; i < 4; i++) {
            float u = i < 2 ? sprite.getU0() : sprite.getU1();
            float v = i == 0 || i == 3 ? sprite.getV1() : sprite.getV0();
            out.addVertex(pose, xyz[i*3], xyz[i*3+1], xyz[i*3+2])
                    .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, 255)
                    .setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }
}
