package o41i.uc.api.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uc.Constants;
import o41i.uc.api.Api;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.kind.IConduitKind;
import org.jetbrains.annotations.Nullable;

public class MultipartConduitBlock extends BaseEntityBlock {
    public static final MapCodec<MultipartConduitBlock> CODEC = simpleCodec(MultipartConduitBlock::new);
    public static final BooleanProperty ITEM = BooleanProperty.create("item");
    public static final BooleanProperty FLUID = BooleanProperty.create("fluid");
    public static final BooleanProperty ENERGY = BooleanProperty.create("energy");

    // Coordinates match the three existing block models exactly.
    public enum Part {
        ITEM("items", MultipartConduitBlock.ITEM, Block.box(3, 10, 0, 6, 13, 16)),
        FLUID("fluids", MultipartConduitBlock.FLUID, Block.box(10, 10, 0, 13, 13, 16)),
        ENERGY("energy", MultipartConduitBlock.ENERGY, Block.box(6, 3, 0, 9, 6, 16));

        public final ResourceLocation id;
        public final BooleanProperty property;
        public final VoxelShape shape;

        Part(String path, BooleanProperty property, VoxelShape shape) {
            this.id = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path);
            this.property = property;
            this.shape = shape;
        }

        public Item item() {
            return switch (this) {
                case ITEM -> Api.ITEM_CONDUIT.value();
                case FLUID -> Api.FLUID_CONDUIT.value();
                case ENERGY -> Api.ENERGY_CONDUIT.value();
            };
        }

        public static @Nullable Part byId(ResourceLocation id) {
            for (Part part : values()) if (part.id.equals(id)) return part;
            return null;
        }

        public static @Nullable Part byKind(IConduitKind<?> kind) {
            return byId(Api.CONDUIT_TYPES_REGISTRY.getKey(kind));
        }
    }

    private static final VoxelShape[] OUTLINES = new VoxelShape[8];
    static {
        for (int mask = 0; mask < OUTLINES.length; mask++) {
            VoxelShape shape = Shapes.empty();
            for (Part part : Part.values()) {
                if ((mask & (1 << part.ordinal())) != 0) shape = Shapes.or(shape, part.shape);
            }
            // Legacy empty hosts remain selectable so they can be repaired or broken.
            OUTLINES[mask] = mask == 0 ? Part.ITEM.shape : shape;
        }
    }

    public MultipartConduitBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(ITEM, false).setValue(FLUID, false).setValue(ENERGY, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ITEM, FLUID, ENERGY);
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConduitBlockEntity(pos, state);
    }

    public static int mask(BlockState state) {
        int result = 0;
        for (Part part : Part.values()) {
            if (state.hasProperty(part.property) && state.getValue(part.property)) result |= 1 << part.ordinal();
        }
        return result;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[mask(state)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[mask(state)];
    }

    public static @Nullable Part partAt(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 local = hit.subtract(pos.getX(), pos.getY(), pos.getZ());
        for (Part part : Part.values()) {
            if (state.getValue(part.property) && part.shape.bounds().inflate(0.0001).contains(local)) return part;
        }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
                || !player.getOffhandItem().isEmpty()) return InteractionResult.PASS;
        Part part = partAt(state, pos, hit.getLocation());
        if (part == null) return InteractionResult.PASS;
        if (!player.getAbilities().mayBuild || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof ConduitBlockEntity host)) return InteractionResult.FAIL;
        if (!host.removePart(part)) return InteractionResult.FAIL;
        if (!player.getAbilities().instabuild) popResource(level, pos, new ItemStack(part.item()));
        return InteractionResult.CONSUME;
    }
}
