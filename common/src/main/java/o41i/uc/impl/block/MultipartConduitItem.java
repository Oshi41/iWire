package o41i.uc.impl.block;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import o41i.uc.api.API;

/**
 * Right-click an existing conduit with this item to install the next missing type.
 */
public class MultipartConduitItem extends BlockItem {
    public MultipartConduitItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (level.getBlockEntity(pos) instanceof MultipartConduitBlockEntity be) {
            ResourceLocation next = API.CONDUIT_TYPES.firstMissing(be.parts());
            if (next == null) return InteractionResult.FAIL;
            if (!level.isClientSide && be.add(next) && ctx.getPlayer() != null && !ctx.getPlayer().getAbilities().instabuild)
                ctx.getItemInHand().shrink(1);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        InteractionResult result = super.useOn(ctx);
        if (result.consumesAction() && !level.isClientSide) {
            // Default first layer for the freshly placed conduit block.
            BlockPos placed = pos.relative(ctx.getClickedFace());
            if (!(level.getBlockEntity(placed) instanceof MultipartConduitBlockEntity)) placed = pos;
            if (level.getBlockEntity(placed) instanceof MultipartConduitBlockEntity be) {
                ResourceLocation next = API.CONDUIT_TYPES.firstMissing(be.parts());
                if (next != null) be.add(next);
            }
        }
        return result;
    }
}
