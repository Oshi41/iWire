package o41i.uc.api.network;

import net.minecraft.world.level.ChunkPos;

import java.util.List;

public interface INetworkData {
    ChunkPos pos();
    List<IConduitSettings> getNodes();
}
