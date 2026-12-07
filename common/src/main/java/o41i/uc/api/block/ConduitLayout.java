package o41i.uc.api.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uc.api.Api;
import o41i.uc.api.blockentity.ConduitBlockEntity;

import java.util.*;

/** Shared, non-intersecting geometry for all six faces. Registry IDs, not insertion order,
 * define lane positions so that the same type meets its neighbour at every face. */
public final class ConduitLayout {
    private ConduitLayout() {}

    public static Map<ResourceLocation, List<AABB>> boxes(BlockGetter level, BlockPos pos,
                                                          Collection<ResourceLocation> installed) {
        var all = new TreeSet<ResourceLocation>();
        if (Api.CONDUIT_TYPES_REGISTRY != null) all.addAll(Api.CONDUIT_TYPES_REGISTRY.keySet());
        var ordered = new ArrayList<>(all);
        var missing = new TreeSet<>(installed);
        missing.removeAll(all);
        // Missing types are still selectable; reserve lanes after the registered entries.
        ordered.addAll(missing);
        double cell = 1.0 / Math.max(1, all.size());
        int count = installed.size();
        double preferredHalf = count <= 3 ? 3.0 / 16.0 : count <= 7 ? 3.0 / 32.0 : 1.0 / 16.0;
        double half = Math.min(preferredHalf, cell * 0.45);
        var result = new LinkedHashMap<ResourceLocation, List<AABB>>();
        for (int i = 0; i < ordered.size(); i++) {
            var id = ordered.get(i);
            if (!installed.contains(id)) continue;
            double c = (i + 0.5) * cell;
            double width = half;
            if (i >= all.size()) {
                double gap = (cell * 0.5 - half) / Math.max(1, missing.size());
                c = (i - all.size() + 0.5) * gap;
                width = gap * 0.3;
            }
            double lo = c - width, hi = c + width;
            var parts = new ArrayList<AABB>();
            parts.add(new AABB(lo, lo, lo, hi, hi, hi));
            for (Direction side : Direction.values()) {
                if (!connected(level, pos, id, side)) continue;
                parts.add(switch (side) {
                    case WEST -> new AABB(0, lo, lo, lo, hi, hi);
                    case EAST -> new AABB(hi, lo, lo, 1, hi, hi);
                    case DOWN -> new AABB(lo, 0, lo, hi, lo, hi);
                    case UP -> new AABB(lo, hi, lo, hi, 1, hi);
                    case NORTH -> new AABB(lo, lo, 0, hi, hi, lo);
                    case SOUTH -> new AABB(lo, lo, hi, hi, hi, 1);
                });
            }
            result.put(id, List.copyOf(parts));
        }
        return result;
    }

    private static boolean connected(BlockGetter level, BlockPos pos, ResourceLocation id, Direction side) {
        if (level == null || !Api.CONDUIT_TYPES_REGISTRY.containsKey(id)) return false;
        BlockPos neighbor = pos.relative(side);
        if (level instanceof Level world && !world.hasChunkAt(neighbor)) return false;
        return level.getBlockEntity(neighbor) instanceof ConduitBlockEntity host && host.contains(id);
    }

    public static VoxelShape shape(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed) {
        VoxelShape shape = Shapes.empty();
        for (var parts : boxes(level, pos, installed).values())
            for (AABB box : parts) shape = Shapes.or(shape, Shapes.create(box));
        return shape;
    }

    public static ResourceLocation at(BlockGetter level, BlockPos pos, Collection<ResourceLocation> installed, Vec3 local) {
        // A ray hit is on the outside of a box. A small epsilon includes its surface,
        // while the physical gaps between lanes prevent a different type matching.
        for (var entry : boxes(level, pos, installed).entrySet())
            for (AABB box : entry.getValue())
                if (box.inflate(0.00001).contains(local)) return entry.getKey();
        return null;
    }
}
