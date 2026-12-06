package o41i.uc.api.registries;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import o41i.uc.Constants;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.platform.Services;

import java.util.function.Supplier;

public class Blocks {
    public static final Holder<Block> CONDUIT = create(
            "conduit",
            () -> new MultipartConduitBlock(BlockBehaviour.Properties.of().strength(0.8f)));

    private static Holder<Block> create(String name, Supplier<Block> createItem) {
        return Services.PLATFORM.register(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                createItem);
    }
}
