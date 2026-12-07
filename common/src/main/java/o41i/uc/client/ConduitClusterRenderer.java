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
import o41i.uc.api.conduit.ConnectionMode;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** The layout remains the authority for collision, selection and visual geometry. */
public final class ConduitClusterRenderer implements BlockEntityRenderer<ConduitBlockEntity> {
    private static final int MARKER_LIGHT = 0x00F000F0;

    private record Material(TextureAtlasSprite body, TextureAtlasSprite cap, int tint) {}

    @Override
    public void render(ConduitBlockEntity host, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var out = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        var geometry = ConduitLayout.geometry(host.getLevel(), host.getBlockPos(), host.types());
        var materials = new HashMap<ResourceLocation, Material>();
        var pose = poses.last();
        for (var entry : geometry.pipes().entrySet()) {
            var id = entry.getKey();
            var material = materials.computeIfAbsent(id, key -> material(atlas, key));
            var boxes = entry.getValue();
            if (boxes.isEmpty()) continue;
            AABB hub = boxes.getFirst();
            var open = EnumSet.noneOf(Direction.class);
            for (int i = 1; i < boxes.size(); i++) {
                AABB arm = boxes.get(i);
                Direction direction = armDirection(hub, arm);
                open.add(direction);
                // No internal end faces and no coincident faces at a joined block boundary.
                cube(out, pose, material.body(), arm, material.tint(), light, overlay,
                        direction.getAxis(), EnumSet.of(direction, direction.getOpposite()));
            }
            // Straight runs use one uninterrupted longitudinal texture, including the hub.
            Direction.Axis straight = open.isEmpty() ? null : open.iterator().next().getAxis();
            if (straight != null) {
                for (Direction side : open) {
                    if (side.getAxis() != straight) { straight = null; break; }
                }
            }
            if (straight == null) {
                cube(out, pose, material.cap(), hub, material.tint(), light, overlay, null, open);
            } else {
                var hideBody = EnumSet.noneOf(Direction.class);
                var hideCaps = EnumSet.copyOf(open);
                for (Direction side : Direction.values()) {
                    if (side.getAxis() == straight) hideBody.add(side);
                    else hideCaps.add(side);
                }
                cube(out, pose, material.body(), hub, material.tint(), light, overlay, straight, hideBody);
                cube(out, pose, material.cap(), hub, material.tint(), light, overlay, null, hideCaps);
            }
        }
        for (var adapter : geometry.adapters()) {
            var material = materials.get(adapter.type());
            renderAdapter(out, pose, material, adapter, light, overlay);
        }
        if (!geometry.connectors().isEmpty()) {
            renderConnectors(out, pose, atlas, geometry, materials, light, overlay);
        }
    }

    private static Material material(Function<ResourceLocation, TextureAtlasSprite> atlas, ResourceLocation id) {
        String material = id.getNamespace().equals(Constants.MOD_ID) ? switch (id.getPath()) {
            case "items" -> "item";
            case "fluids" -> "fluid";
            case "energy", "heat", "chemical", "essence", "mana", "ae2", "rs" -> id.getPath();
            default -> null;
        } : null;
        var kind = Api.CONDUIT_TYPES_REGISTRY == null ? null : Api.CONDUIT_TYPES_REGISTRY.get(id);
        int tint = material != null ? 0xFFFFFF : kind == null ? 0x808080 : kind.color();
        String name = material != null ? material : "neutral";
        return new Material(atlas.apply(texture(name + "_conduit")),
                atlas.apply(texture(name + "_conduit_end")), tint);
    }

    private static void renderConnectors(VertexConsumer out, PoseStack.Pose pose,
            Function<ResourceLocation, TextureAtlasSprite> atlas, ConduitLayout.Geometry geometry,
            Map<ResourceLocation, Material> materials, int light, int overlay) {
        // Opaque vanilla metal is guaranteed to be in the block atlas on all loaders.
        var metal = atlas.apply(ResourceLocation.withDefaultNamespace("block/iron_block"));
        var arrow = atlas.apply(texture("connector_arrow"));
        var disabled = atlas.apply(texture("connector_disabled"));
        for (var connector : geometry.connectors()) {
            for (int i = 0; i < connector.housing().size(); i++) {
                AABB box = connector.housing().get(i);
                // The first mounting plate lies flush against the machine face.
                var hidden = i == 0 ? EnumSet.of(connector.side()) : EnumSet.noneOf(Direction.class);
                cube(out, pose, metal, box, i == 3 ? 0xD29A48 : i == 1 ? 0x8B949E : 0x59616C,
                        light, overlay, null, hidden);
            }
            for (var port : connector.ports()) {
                for (AABB support : port.supports()) {
                    cube(out, pose, metal, support, 0x59616C, light, overlay,
                            null, EnumSet.noneOf(Direction.class));
                }
                cube(out, pose, metal, port.socket(), 0x959DA6, light, overlay,
                        null, EnumSet.noneOf(Direction.class));
                var material = materials.get(port.type());
                // The colored collar remains outside the common housing. Use the same
                // material as the pipe so the player can identify it at a glance.
                cube(out, pose, material.cap(), port.collar(), material.tint(), light, overlay,
                        null, EnumSet.noneOf(Direction.class));
                // Four side faces carry the same directional glyph. Axial faces are
                // omitted; they touch the pipe and socket. Slight offset avoids z-fighting.
                var side = port.side();
                var collar = port.collar();
                double minWidth = Math.min(collar.maxX - collar.minX,
                        Math.min(collar.maxY - collar.minY, collar.maxZ - collar.minZ));
                var decal = collar.inflate(Math.min(0.0004, minWidth / 64));
                cube(out, pose, port.mode() == ConnectionMode.NONE ? disabled : arrow,
                        decal, 0xFFFFFF, MARKER_LIGHT, overlay, side.getAxis(),
                        EnumSet.of(side, side.getOpposite()), true,
                        ConduitLayout.reverseArrowV(side, port.mode()));
            }
        }
    }

    /** Draw a continuous rectangular transition, not the conservative collision
     * stair steps. Both end sections exactly match their adjoining straight pipes. */
    private static void renderAdapter(VertexConsumer out, PoseStack.Pose pose, Material material,
                                      ConduitLayout.Adapter adapter, int light, int overlay) {
        Direction side = adapter.side();
        var hidden = EnumSet.of(side, side.getOpposite());
        cube(out, pose, material.body(), adapter.inner(), material.tint(), light, overlay,
                side.getAxis(), hidden);
        cube(out, pose, material.body(), adapter.outer(), material.tint(), light, overlay,
                side.getAxis(), hidden);
        for (Direction normal : Direction.values()) {
            if (normal.getAxis() == side.getAxis()) continue;
            adapterFace(out, pose, material, adapter, normal, light, overlay);
        }
    }

    // Bit 0/1/2 denotes the high coordinate on X/Y/Z respectively. These
    // windings match cube() and therefore point outwards on all six faces.
    private static int[] corners(Direction side) {
        return switch (side) {
            case NORTH -> new int[] {0,2,3,1};
            case SOUTH -> new int[] {5,7,6,4};
            case WEST -> new int[] {4,6,2,0};
            case EAST -> new int[] {1,3,7,5};
            case DOWN -> new int[] {4,0,1,5};
            case UP -> new int[] {2,6,7,3};
        };
    }

    private static int axisIndex(Direction.Axis axis) {
        return switch (axis) { case X -> 0; case Y -> 1; case Z -> 2; };
    }

    private static void adapterFace(VertexConsumer out, PoseStack.Pose pose, Material material,
                                    ConduitLayout.Adapter adapter, Direction normal, int light, int overlay) {
        Direction.Axis axis = adapter.side().getAxis();
        int axial = axisIndex(axis);
        int cross = 3 - axial - axisIndex(normal.getAxis());
        boolean positive = adapter.side().getAxisDirection() == Direction.AxisDirection.POSITIVE;
        int[] corners = corners(normal);
        var xyz = new float[12];
        for (int i = 0; i < 4; i++) {
            boolean outer = ((corners[i] & (1 << axial)) != 0) == positive;
            AABB section = outer ? adapter.outer() : adapter.inner();
            for (Direction.Axis coordinate : Direction.Axis.values()) {
                int c = axisIndex(coordinate);
                boolean high = (corners[i] & (1 << c)) != 0;
                if (c == axial) high = outer != positive;
                xyz[i*3+c] = (float)(high ? max(section,coordinate) : min(section,coordinate));
            }
        }
        float ax=xyz[3]-xyz[0], ay=xyz[4]-xyz[1], az=xyz[5]-xyz[2];
        float bx=xyz[6]-xyz[0], by=xyz[7]-xyz[1], bz=xyz[8]-xyz[2];
        float nx=ay*bz-az*by, ny=az*bx-ax*bz, nz=ax*by-ay*bx;
        float length=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        if (!(length > 0)) return;
        nx/=length; ny/=length; nz/=length;
        float shade = shade(normal);
        int tint=material.tint();
        int r=Math.round(((tint >> 16)&255)*shade), g=Math.round(((tint >> 8)&255)*shade), b=Math.round((tint&255)*shade);
        var sprite=material.body();
        for (int i = 0; i < 4; i++) {
            float u=(corners[i] & (1 << cross)) != 0 ? 1 : 0;
            float v=xyz[i*3+axial];
            out.addVertex(pose, xyz[i*3],xyz[i*3+1],xyz[i*3+2]).setColor(r,g,b,255)
                    .setUv(sprite.getU0()+(sprite.getU1()-sprite.getU0())*u,
                            sprite.getV0()+(sprite.getV1()-sprite.getV0())*v)
                    .setOverlay(overlay).setLight(light).setNormal(pose,nx,ny,nz);
        }
    }

    private static float shade(Direction normal) {
        return switch (normal) {
            case UP -> 1.0f; case DOWN -> 0.62f;
            case NORTH, SOUTH -> 0.82f; case WEST, EAST -> 0.70f;
        };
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
        cube(out, pose, sprite, b, tint, light, overlay, axis, hidden, false, false);
    }

    private static void cube(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite,
                             AABB b, int tint, int light, int overlay, Direction.Axis axis,
                             EnumSet<Direction> hidden, boolean localUv, boolean reverseV) {
        float x = (float)b.minX, X = (float)b.maxX, y = (float)b.minY, Y = (float)b.maxY;
        float z = (float)b.minZ, Z = (float)b.maxZ;
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, localUv, reverseV, Direction.NORTH, x,y,z, x,Y,z, X,Y,z, X,y,z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, localUv, reverseV, Direction.SOUTH, X,y,Z, X,Y,Z, x,Y,Z, x,y,Z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, localUv, reverseV, Direction.WEST, x,y,Z, x,Y,Z, x,Y,z, x,y,z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, localUv, reverseV, Direction.EAST, X,y,z, X,Y,z, X,Y,Z, X,y,Z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, localUv, reverseV, Direction.DOWN, x,y,Z, x,y,z, X,y,z, X,y,Z);
        face(out, pose, sprite, b, tint, light, overlay, axis, hidden, localUv, reverseV, Direction.UP, x,Y,z, x,Y,Z, X,Y,Z, X,Y,z);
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
                             EnumSet<Direction> hidden, boolean localUv, boolean reverseV,
                             Direction normal, float... xyz) {
        if (hidden.contains(normal)) return;
        Direction.Axis cross = null;
        if (axis != null) {
            for (Direction.Axis candidate : Direction.Axis.values())
                if (candidate != axis && candidate != normal.getAxis()) cross = candidate;
        }
        // Directional shading gives the metallic housing readable depth even in flat daylight.
        float shade = shade(normal);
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
                // Preserve world-aligned longitudinal UVs for ordinary pipe runs.
                // Direction glyphs instead occupy the complete local collar face.
                v = localUv ? (float)((coord(xyz, i, axis) - min(box, axis)) / (max(box, axis) - min(box, axis)))
                        : coord(xyz, i, axis);
                if (reverseV) v = 1 - v;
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
