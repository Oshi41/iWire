# Intelligent Wire Architecture

This document describes the implementation in the current source tree. It is an architectural reference, not a claim that every loader or integration has completed production validation.

## Module layout

| Module | Responsibility |
| --- | --- |
| `common` | Shared wire blocks and block entities, lane geometry and rendering, wire kinds, network graph and manager, storage contracts, Jade integration, mixins, tests |
| `fabric` | Fabric registry implementation, Item and Fluid Transfer API adapters, chunk and break lifecycle hooks |
| `forge` | Forge registry implementation, Container and Forge capability adapters, chunk and break lifecycle hooks |
| `neoforge` | NeoForge registry implementation, vanilla Container and NeoForge capability adapters, chunk and break lifecycle hooks |
| `buildSrc` | Shared Gradle conventions for the multiloader build |

`Api.init()` registers the shared block, block entity, wire items, wire-kind registry, network probe, and the development/debug machine. Loader implementations are selected through `IPlatformHelper` and `Services`.

Java `ServiceLoader` resources live in each loader module:

- `fabric/src/main/resources/META-INF/services/o41i.iW.platform.services.IPlatformHelper`
- `forge/src/main/resources/META-INF/services/o41i.iW.platform.services.IPlatformHelper`
- `neoforge/src/main/resources/META-INF/services/o41i.iW.platform.services.IPlatformHelper`

## Multipart runtime model

`MultipartWireBlock` is an invisible multipart-style block backed by `WireBlockEntity`.

Each `WireBlockEntity` owns a type-keyed map of `IWire` instances. There is at most one lane for a `ResourceLocation` at a block position. `WirePart` is the normal server-side implementation and stores:

- the host block entity and wire kind ID;
- connection mode for each of the six directions;
- disconnected state for each direction;
- redstone mode, priority, and network assignment;
- endpoint availability and transfer-rate state.

The block entity persists lane types and their per-direction state in NBT. It also publishes transfer-rate and endpoint-availability values to the client-facing block entity update state.

### Placement and removal

`WireItem` adds a lane to an existing multipart host. If no host exists, normal block placement creates `MultipartWireBlock`; `setPlacedBy()` adds the lane to the new host.

On the server:

- `WireBlockEntity.removePart(type)` removes one lane.
- Removing the final lane removes the multipart block.
- Loader break events call `MultipartWireBlock.interceptBreak()` so mining may remove only the ray-hit lane.
- Fabric uses `PlayerBlockBreakEvents.BEFORE`; Forge and NeoForge use lowest-priority break events.
- Vanilla loot/dynamic drops and placement both account for multipart lane items.

The removed lane item is the caller's responsibility. `removePart()` only removes the host or updates the host state.

### Geometry and rendering

`WireLayout` owns lane placement, pipe geometry, ray selection, and neighbor arms.

- Lane centers use a fixed 1.6-pixel pipe diameter.
- Built-in kinds occupy reserved positions in a nine-by-nine grid.
- Third-party kinds receive remaining positions in sorted resource-ID order.
- Up to 81 distinct lane types are supported.
- Adding or removing lanes does not resize or relocate existing lanes.
- Arms are generated only for matching, physically connected wire types.
- `WireLayout.at()` and `WireLayout.select()` map ray hits back to a lane.

`WireClusterRenderer` asks `WireLayout` for the current pipe boxes and textures every render. Built-in lane textures are recognized by kind ID; unknown kinds use a concrete base tinted with the kind color.

## Wire kinds

`IWireKind<T>` defines:

- a display color;
- loader-neutral storage discovery for a block position and side;
- a transfer limit per tick;
- display units;
- resource matching semantics.

The built-in kinds are:

| Kind | Resource type | Status |
| --- | --- | --- |
| `items` | `ItemStack` | Loader adapters exist for Fabric, Forge, NeoForge, and vanilla containers |
| `fluids` | `Fluid` | Loader adapters exist for Fabric, Forge, and NeoForge |
| `energy` | `Long` | Forge and NeoForge adapters exist; Fabric is not implemented |
| Heat, chemical, essence, mana, AE2, RS | External placeholders | Render/topology nodes only; no external storage adapters |

External kinds are registered when their optional mod is loaded, or when development/debug mode is active. `ExternalWireKind.createFrom()` returns no storage implementation.

The development/debug machine is an optional block registered in development environments or with the `iwire.debug_machine` system property. It supplies a test `IStorageCap` to exercise discovery and scheduled transfer.

## Storage and transfer contracts

`IStorageCap<T>` is the common transfer boundary. Implementations expose slots and:

- read/query operations;
- non-mutating simulations;
- insert and extract operations;
- amount/resource semantics.

`UniStack<T>` carries a resource and amount without requiring network code to know loader-specific storage APIs.

Current implementations include:

- `ItemStorageCap` for vanilla containers;
- `ForgeItemCap`, `ForgeFluidCap`, and `ForgeEnergyCap`;
- `FabricItemCap` and `FabricFluidCap`.

The generic contract is intended to isolate network logic from loader APIs. It does not yet prove transaction safety for every real-world implementation.

### Endpoint discovery

At server tick time, `WireNetworkManager` asks `WorldNetworkAccess` for endpoint connections. Discovery:

1. excludes wire-host targets;
2. resolves the block's kind adapter;
3. applies redstone state to the wire face when configured;
4. creates one `IConnection<T>` per returned storage slot;
5. retains the discovered wrappers only until the next refresh.

Endpoint wrappers are rebuilt only for faces marked dirty by block changes, wire mode changes, chunk reloads, or live topology reconciliation. When the adjacent block or wire state changes, only the affected wire's face and the opposite face on its neighbor are rediscovered. Wrappers and endpoint availability are not saved or restored: they are derived live state.

There is no periodic endpoint rescan. This keeps a normal ticking network independent of endpoint refresh intervals and avoids rebuilding every external-capability wrapper. Loader or mod-specific capability invalidation should route a block/wire change through `blockChanged()` or mark the affected face dirty; the network cannot infer an invisible external handler replacement without a world/block event.

### Experimental transfer scheduler

`WireTransfer` is a server-side, per-network scheduler enabled only by `enableExperimentalTransfers=true`.

The default setting is disabled. When enabled:

1. collect `IMPORT` and `EXPORT` connections;
2. sort exports by priority and stable position/side/slot;
3. simulate extraction and insertion;
4. extract, insert, and restore only the difference if an insertion accepts less than expected;
5. record moved units and update per-wire/per-network metrics.

The scheduler remains a conservative implementation, not a production transfer guarantee:

- partial commit recovery depends on storage implementations behaving predictably;
- Fabric energy has no adapter;
- external kinds have no adapter;
- filters, redstone scheduling, and rule engines are not implemented;
- transfer settings are experimental and should be used only in disposable worlds.

`IWire.tick()` is a reserved hook. `WirePart.tick()` does not perform scheduling; scheduling belongs to `WireNetworkManager`.

## Network lifecycle

`ServerLevelMixin` creates one `WireNetworkManager` per `ServerLevel`. `WireNetworkManager.tick()` is called at the end of each server-level tick.

`LevelMixin` informs the manager after successful `Level.setBlock()` calls. Block entities and chunk callbacks provide additional notifications.

### Live reconciliation

The manager separates:

- persistent logical topology: a `NetworkGraph<Key>`;
- live loaded Minecraft nodes: `Map<Key,IWire>`;
- live network views: `Map<UUID,WireNetwork>`;
- watched chunk positions and loaded/unloaded state.

`Key(pos, type)` identifies one logical lane.

Each tick, `WireNetworkManager`:

1. polls watched chunks;
2. coalesces dirty positions;
3. reads currently loaded wire hosts;
4. suspends missing or unloaded vertices;
5. adds or replaces live parts;
6. adds/removes same-kind edges in the six directions;
7. updates live network views;
8. refreshes endpoint availability;
9. runs experimental transfers when enabled.

Wire kinds remain isolated: only a matching `ResourceLocation` can connect across an edge.

### Graph identity

`NetworkGraph<K>` is a Minecraft-independent server graph implementation.

- vertices remain in the saved graph while their chunks are unloaded;
- dormant vertices are never assigned loaded network views or used for transfers;
- edges are added and removed incrementally;
- merges preserve the larger component;
- oldest creation wins equal-size merge ties;
- UUID is a final deterministic tie-breaker;
- when a component splits, the largest fragment retains the component UUID;
- deterministic tied fragments receive new UUIDs.

The graph caches bounded BFS route results. Cache entries are invalidated by topology or activity changes.

`WireNetworkManager.route()` is used to authorize transfer routing. A route is valid only when all required hops exist in the same loaded, active component and the search budgets are respected.

## Persistence

Per-dimension `NetworkSavedData` stores:

- network UUID;
- creation serial;
- `(position, kind)` members;
- logical edges;
- cumulative network statistics.

Block entity NBT separately persists installed lanes, side modes, disconnected sides, redstone mode, priority, and transfer-rate display values.

Persistence deliberately does not serialize live `IWire` objects or capability wrappers. After a chunk or dimension reload:

1. saved graph vertices become dormant;
2. chunk/block events mark positions dirty;
3. reconciliation verifies real loaded block entities;
4. live views are rebuilt and endpoint discovery runs again.

Topology changes mark SavedData dirty immediately. The periodic `statsFlushTicks` setting marks it dirty for normal Minecraft world saves. This is not a crash-durable fsync transaction.

## Chunk lifecycle

`NetworkChunkEvents` is the loader-neutral chunk bridge. Fabric, Forge, and NeoForge call it for server chunk load/unload events and dispatch callbacks to the server thread.

The manager tracks nearby chunks for known wire positions. It never force-loads chunks. A missing chunk suspends live activity but retains its saved topology membership and edges.

Chunk state records include known member keys and network UUIDs. It is a topology hint; live reconciliation remains authoritative.

## Configuration

Forge and NeoForge use native `ModConfigSpec` TOML files registered through their mod containers. Both expose the shared settings screen in the Minecraft mod list. Fabric uses a ModMenu config-screen entry point and stores the same settings in `iwire-network.properties` under Fabric's config directory.

| Setting | Meaning |
| --- | --- |
| `maxPathHops` | Maximum wire-to-wire route length |
| `maxVisited` | Maximum graph nodes considered during bounded BFS |
| `statsFlushTicks` | Interval for marking network statistics SavedData dirty |
| `enableExperimentalTransfers` | Enables the scheduled transfer implementation |

Settings are loaded once per `WireNetworkManager`, so the level/restart must be reloaded to apply changes.

## Diagnostics

`NetworkStats` tracks route calls, cache hits, search counts, visited nodes, elapsed graph and endpoint time, transfer calls/units/time, endpoint scans, topology changes, creation time, and last activity.

`NetworkProbeItem` is a one-stack diagnostic item. Right-click a wire host to inspect the ray-selected lane; sneak-right-click to inspect all lanes. It reports network membership, slot endpoint count, routing metrics, transfer metrics, timing, and creation/activity timestamps.

Jade integration reports the selected wire type and abbreviated configured sides plus approximate transfer rate.

## Thread and mutation boundaries

Topology reconciliation, live network mutation, NBT operations, capability discovery, and transfer commits must remain on the server thread.

The graph package has no Minecraft or capability dependencies. Loader lifecycle callbacks queue or execute through the server thread. External capability handlers are not assumed to be thread-safe.

## Loader adapters

### Fabric

- Fabric registry builder for the wire-kind registry
- Fabric Item Transfer API for item storage
- Fabric Fluid Transfer API for fluid storage
- no Fabric energy implementation
- Fabric chunk load/unload and break listeners

### Forge

- custom/mapped wire-kind registry
- vanilla `Container` item discovery
- Forge item-handler, fluid-handler, and energy capabilities
- Forge chunk load/unload and break events

### NeoForge

- `DeferredHolder` wire-kind registrations
- vanilla `Container` item discovery
- NeoForge item, fluid, and energy block capabilities
- NeoForge chunk load/unload and break events

## Extension guide

### Add a wire kind

1. Implement `IWireKind<T>`.
2. Add a matching item and model/block texture assets.
3. Register the kind and item in `Api.init()`.
4. Implement loader-neutral or loader-specific `IStorageCap<T>` discovery.
5. Define resource matching and transfer units/limits.
6. Add geometry, transfer, partial-commit, and reload tests.

### Add a storage adapter

1. Implement `IStorageCap<T>` for the loader API.
2. Map sided access and slot semantics explicitly.
3. Implement non-mutating simulations.
4. Preserve native amount/resource metadata.
5. Verify partial insertion, rejected insertion, invalidation, and exceptions.
6. Return the adapter from `IPlatformHelper` or the kind implementation.

### Add a filter or rule system

The existing `IFilter` and `INbt` packages are extension points only. Persisting a filter instance is not implemented. A future system should store filter/rule state on the wire or block entity, apply it before extraction/insertion, and validate it against server-authoritative endpoints.
