package o41i.uc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import o41i.uc.Constants;
import o41i.uc.api.Api;
import o41i.uc.api.block.ConduitLayout;
import o41i.uc.api.blockentity.ConduitBlockEntity;

import java.util.EnumSet;

/** The layout remains the authority for collision, selection and visual geometry. */
public final class ConduitClusterRenderer implements BlockEntityRenderer<ConduitBlockEntity> {
    @Override
    public void render(ConduitBlockEntity host, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var out = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        for (var entry : ConduitLayout.boxes(host.getLevel(), host.getBlockPos(), host.types()).entrySet()) {
            var id = entry.getKey();
            String material = id.getNamespace().equals(Constants.MOD_ID) ? switch (id.getPath()) {
                case "items" -> "item";
                case "fluids" -> "fluid";
                case "energy", "heat", "chemical", "essence", "mana", "ae2", "rs" -> id.getPath();
                default -> null;
            } : null;
            var kind = Api.CONDUIT_TYPES_REGISTRY.get(id);
            int tint = material != null ? 0xFFFFFF : kind == null ? 0x808080 : kind.color();
            String name = material != null ? material : "neutral";
            var body = atlas.apply(texture(name + "_conduit"));
            var cap = atlas.apply(texture(name + "_conduit_end"));
            var boxes = entry.getValue();
            if (boxes.isEmpty()) continue;
            AABB hub = boxes.getFirst();
            var open = EnumSet.noneOf(Direction.class);
            for (int i = 1; i < boxes.size(); i++) {
                AABB arm = boxes.get(i);
                Direction direction = armDirection(hub, arm);
                open.add(direction);
                // No internal end faces and no coincident faces at a joined block boundary.
                cube(out, poses.last(), body, arm, tint, light, overlay,
                        direction.getAxis(), EnumSet.of(direction, direction.getOpposite()));
            }
            // Straight runs use one uninterrupted longitudinal texture, including the hub.
            // Ends get a socket; elbows and branches use the machined junction face.
            Direction.Axis straight = open.isEmpty() ? null : open.iterator().next().getAxis();
            if (straight != null) {
                for (Direction side : open) {
                    if (side.getAxis() != straight) { straight = null; break; }
                }
            }
            if (straight == null) {
                cube(out, poses.last(), cap, hub, tint, light, overlay, null, open);
            } else {
                var hideBody = EnumSet.noneOf(Direction.class);
                var hideCaps = EnumSet.copyOf(open);
                for (Direction side : Direction.values()) {
                    if (side.getAxis() == straight) hideBody.add(side);
                    else hideCaps.add(side);
                }
                cube(out, poses.last(), body, hub, tint, light, overlay, straight, hideBody);
                cube(out, poses.last(), cap, hub, tint, light, overlay, null, hideCaps);
            }
        }
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "block/" + name);
    }

    private static Direction armDirection(AABB hub, AABB arm) {
        if (arm.maxX <= hub.minX) return Direction.WEST;
        if (arm.minX >= hub.maxX) return Direction.EAST;
        if (arm.maxY <= hub.minY) return Direction.DOWN;
        if (arm.minY >= hub.maxY) return Direction.UP;
        if (arm.maxZ <= hub.minZ) return Direction.NORTH;
        return Direction.SOUTH;
    }

    private static void cube(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite,
                             AABB b, int tint, int light, int overlay, Direction.Axis axis,
                             EnumSet<Direction> hidden) {
        float x = (float)b.minX, X = (float)b.maxX, y = (float)b.minY, Y = (float)b.maxY;
        float z = (float)b.minZ, Z = (float)b.maxZ;
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, Direction.NORTH, x,y,z, x,Y,z, X,Y,z, X,y,z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, Direction.SOUTH, X,y,Z, X,Y,Z, x,Y,Z, x,y,Z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, Direction.WEST, x,y,Z, x,Y,Z, x,Y,z, x,y,z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, Direction.EAST, X,y,z, X,Y,z, X,Y,Z, X,y,Z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, Direction.DOWN, x,y,Z, x,y,z, X,y,z, X,y,Z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, Direction.UP, x,Y,z, x,Y,Z, X,Y,Z, X,Y,z);
    }

    private static double min(AABB b, Direction.Axis axis) {
        return switch (axis) { case X -> b.minX; case Y -> b.minY; case Z -> b.minZ; };
    }
    private static double max(AABB b, Direction.Axis axis) {
        return switch (axis) { case X -> b.maxX; case Y -> b.maxY; case Z -> b.maxZ; };
    }
    private static float coord(float[] xyz, int i, Direction.Axis axis) {
        return xyz[i * 3 + switch (axis) { case X -> 0; case Y -> 1; case Z -> 2; }];
    }

    private static void face(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite,
                             AABB box, int tint, int light, int overlay, Direction.Axis axis,
                             EnumSet<Direction> hidden, Direction normal, float... xyz) {
        if (hidden.contains(normal)) return;
        Direction.Axis cross = null;
        if (axis != null) {
            for (Direction.Axis candidate : Direction.Axis.values())
                if (candidate != axis && candidate != normal.getAxis()) cross = candidate;
        }
        // Directional shading gives the metallic housing readable depth even in flat daylight.
        float shade = switch (normal) {
            case UP -> 1.0f; case DOWN -> 0.62f;
            case NORTH, SOUTH -> 0.82f; case WEST, EAST -> 0.70f;
        };
        int r = Math.round(((tint >> 16) & 255) * shade);
        int g = Math.round(((tint >> 8) & 255) * shade);
        int b = Math.round((tint & 255) * shade);
        for (int i = 0; i < 4; i++) {
            float u, v;
            if (axis == null || cross == null) {
                u = i < 2 ? 0 : 1;
                v = i == 0 || i == 3 ? 1 : 0;
            } else {
                u = (float)((coord(xyz, i, cross) - min(box, cross)) / (max(box, cross) - min(box, cross)));
                // Block-local longitudinal UVs: texture details retain their position and
                // orientation along the pipe, rather than stretching one icon over each arm.
                v = coord(xyz, i, axis);
            }
            u = Math.max(0, Math.min(1, u));
            v = Math.max(0, Math.min(1, v));
            out.addVertex(pose, xyz[i*3], xyz[i*3+1], xyz[i*3+2])
                    .setColor(r, g, b, 255)
                    .setUv(sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u,
                           sprite.getV0() + (sprite.getV1() - sprite.getV0()) * v)
                    .setOverlay(overlay).setLight(light)
                    .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }
}
