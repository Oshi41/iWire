package o41i.uc.api.registries;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uc.Constants;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.platform.Services;

import java.util.Arrays;

public class BlockEntities {
    public static final Holder<BlockEntityType<?>> CONDUIT = create("conduit", ConduitBlockEntity::new, Blocks.CONDUIT);

    private static <T extends BlockEntity> Holder<BlockEntityType<?>> create(String name,
                                                                             BlockEntityType.BlockEntitySupplier<T> supplier,
                                                                             Holder<Block>... blocks) {
        return Services.PLATFORM.register(
                Registries.BLOCK_ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                () -> BlockEntityType.Builder.of(supplier, Arrays.stream(blocks).map(Holder::value).toArray(Block[]::new))
                        .build(null));
    }
}
