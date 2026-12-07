package o41i.uc.api.block;

import net.minecraft.world.level.block.Block;

/** A visual stress-test target for every conduit type on every face.
 * The common network adapter supplies an inert endpoint; no block entity or tick is needed.
 */
public final class DebugUniversalMachineBlock extends Block {
    public DebugUniversalMachineBlock(Properties properties) {
        super(properties);
    }
}
