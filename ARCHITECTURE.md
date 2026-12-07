# Implementation Architecture

## Modules

- `common` contains shared conduit blocks, block entities, network logic, capability contracts, rendering, mixins, and kind definitions.
- `fabric` supplies Fabric registration, fluid transfer storage support, break handling, and the platform service.
- `forge` supplies Forge/NeoForge-era registrations and capabilities for this repository's Forge loader target.
- `neoforge` supplies NeoForge block capabilities and registration.
- `buildSrc` contains shared Gradle conventions for the multiloader build.

Loader implementations are selected through `IPlatformHelper` and Java `ServiceLoader` in `Services`.

## Runtime data model

### Multipart host

`MultipartConduitBlock` is a block entity-based multipart. `ConduitBlockEntity` owns a map of `ResourceLocation -> IConduit`.

Each map entry represents one lane, such as `universal_conduits/items`, `universal_conduits/fluids`, or an optional external kind. There can be at most one conduit for a type in a block position.

`ConduitPart` is the default server-side node implementation. It stores its block entity, type, a connection mode for each of the six faces, redstone mode, priority, and assigned network reference. Each face defaults to `IMPORT`; empty-hand right-click cycles that face through `IMPORT`, `EXPORT`, and `NONE`. Sneak-right-click continues to remove the selected conduit lane.

### Geometry

`ConduitLayout.boxes` derives lanes from the full conduit-kind registry. It sorts resource IDs so adjacent clients and servers reserve the same lane for the same type.

The layout creates one small central cluster and arms toward matching conduit types in neighboring blocks. `ConduitLayout.at` maps a ray hit to a lane for partial removal.

`ConduitClusterRenderer` renders every installed lane by asking `ConduitLayout` for its boxes. Built-in textures are used for known conduit kinds; other kinds use white concrete tinted with the kind color.

### Placement and removal

`ConduitItem` first adds a lane to an existing conduit block entity. When no multipart host exists, normal block placement creates the block and `setPlacedBy` adds the lane.

On the server, `ConduitBlockEntity.removePart` removes one type. If that was the final type, it removes the block. The removed item is supplied by the block interaction or break event rather than by `removePart` itself.

Loader break events call `MultipartConduitBlock.interceptBreak` so a multipart cluster can cancel whole-block mining and remove only the ray-hit lane.

## Network lifecycle

`ServerLevelMixin` creates one `ConduitNetworkManager` for each `ServerLevel`. `LevelMixin` marks successful block changes dirty so neighboring topology can be rebuilt.

### Rebuild

`ConduitNetworkManager.tick`:

1. Batches dirty positions and optional rebuild flags.
2. Resolves loaded conduit block entities into live `Key(pos, type)` entries.
3. Removes stale live entries.
4. Traverses same-type adjacency in the six directions.
5. Creates sorted connected components.
6. Reuses a previous network UUID when possible.
7. Assigns the resulting `ConduitNetwork` to every conduit part.
8. Discovers adjacent storage slots through `WorldNetworkAccess` and builds the network's connection list.
9. Each server tick transfers resources from `IMPORT` connections to `EXPORT` connections, applying endpoint priority and a per-resource transfer limit.

Components only connect matching conduit kinds. A fluid conduit cannot join an item conduit network, even if they share a physical block position.

### Persistence

`ConduitNetworkManager.chunkState` saves network UUID membership for conduit positions in a chunk. `chunkLoaded` restores candidate IDs and marks positions dirty.

Chunk unload removes live objects and memberships for that chunk, then rebuilds when chunks return. The host block entity NBT independently preserves installed parts and settings.

This persistence is topology state rather than resource state. Inventories, fluid tanks, and energy storage remain owned by their external blocks.

## Capability and transfer model

### Conduit kinds

`IConduitKind<T>` defines a display color and a method to create an `IStorageCap<T>` for a block position.

- `ItemKindConduit` discovers a vanilla `Container` or a nearby player inventory.
- `FluidKindConduit` delegates to the current loader's fluid capability API.
- `EnergyKindConduit` delegates to the current loader's energy capability API.
- `ExternalConduitKind` reserves an optional kind with a color but has no storage implementation.

### Generic storage

`IStorageCap<T>` exposes slot count, `getStack`, simulation methods, `insert`, and `extract`. Transfers simulate both ends before extracting, then restore any resource the destination unexpectedly refuses.

`UniStack<T>` carries a resource and amount while wrapping loader-specific item/fluid/energy representations. Implementations include:

- `ItemStorageCap` for vanilla containers
- `ForgeItemCap` for Forge and NeoForge item-handler capabilities
- `FabricItemCap` for Fabric Transfer API item storage
- `ForgeFluidCap` / `ForgeEnergyCap` for Forge and NeoForge-style capability handlers
- `FabricFluidCap` for Fabric storage

The generic model is the intended boundary between loader-specific transfer APIs and network logic.

### Transfer flow

1. A network rebuild discovers compatible storage slots adjacent to each conduit face.
2. Each slot becomes an `IConnection<T>` with its side's mode, priority, storage adapter, and resource slot.
3. Per server tick, Import endpoints provide source stacks and Export endpoints are visited in descending priority order.
4. The source and target adapters simulate the requested amount; the actual extraction and insertion then execute.
5. Any unexpectedly rejected remainder is reinserted into the source, and an error is logged if the adapter cannot restore it.
6. Each conduit records moved units. Every 20 game ticks, the host synchronizes the approximate per-second rate for Jade.

`RedstoneMode` and filters remain future work. `priority` currently ranks Export endpoints. `IConduit.tick` is a reserved extension hook; transfer scheduling is owned by `ConduitNetworkManager`.

## Loader adapters

### Fabric

- Registers custom simple registries through Fabric RegistryBuilder.
- Supports Fabric Transfer API fluid and item storage.
- Returns `null` for energy.
- Uses a `PlayerBlockBreakEvents.BEFORE` listener for lane-aware mining.

### Forge

- Uses custom/mapped registries and deferred registration events.
- Implements Forge fluid, energy, and item-handler capabilities.
- Uses a lowest-priority `BlockEvent.BreakEvent` listener.

### NeoForge

- Uses NeoForge `DeferredHolder` and register events.
- Discovers block and entity fluid/energy capabilities and block item-handler capabilities at the adjacent position.
- Uses a lowest-priority `BlockEvent.BreakEvent` listener.

## Extension guide

### Add a conduit kind

1. Implement `IConduitKind<T>` with a color and `createFrom` adapter.
2. Register it in `Api.init`.
3. Register a `ConduitItem` for it.
4. Add a block and item texture, language key, and recipe if the kind is user-facing.
5. Implement external connection discovery.
6. Add insert/extract tests.

### Add a storage loader

1. Implement `IStorageCap<T>` in the loader module.
2. Return it from the loader `IPlatformHelper`.
3. Map direction and slot semantics explicitly.
4. Verify transactions and partial transfers.
5. Add loader-specific unit or integration tests.

### Add a transfer adapter

1. Implement every `IStorageCap` operation, including non-mutating simulation.
2. Return the adapter from the loader's `IPlatformHelper`.
3. Verify that the resource kind's matching, transfer limit, and display unit are correct.
4. Add loader integration tests for permissions, side semantics, and partial transfers.
