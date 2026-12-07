# Implementation Review

## Executive summary

Universal Conduits is an early-stage Minecraft 1.21 multiloader implementation. The multipart block, deterministic conduit geometry, platform-specific item/fluid/energy adapters, network component rebuilding, and chunk-state hooks form a working transfer foundation. Adjacent storage discovery and scheduled transfers now support items, fluids, and energy where the loader exposes the matching adapter. Optional external conduit kinds still lack adapters.

The common module test task and compile tasks for all three loaders pass with JDK 21. Transfer behavior has unit coverage for successful and partial transfers. Integration testing in Minecraft remains outstanding.

## What works

- A world position can hold multiple conduit types in one `ConduitBlockEntity`.
- Conduit type determines a stable lane in `ConduitLayout`, while neighboring blocks connect only through matching type lanes.
- Conduit items add parts to an existing multipart block and place a new block when needed.
- Shift-right-click and loader break events remove a specific hit lane instead of removing the whole cluster.
- Drops and NBT preserve every installed type plus side-specific connection modes, redstone mode, and priority.
- The custom block entity renderer displays each installed type and uses registry colors or built-in textures.
- Server levels rebuild same-type connected components and assign stable network IDs.
- Chunk load/unload hooks retain network membership and mark affected conduit nodes for rebuilding.
- Item, Forge fluid/energy/item-handler, NeoForge fluid/energy/item-handler, and Fabric fluid/item-storage adapters exist.
- Connections are discovered on each conduit face, and import endpoints transfer to export endpoints in the same conduit network.
- Players can cycle a clicked face through Import, Export, and None; Jade shows configured face modes and an approximate transfer rate.
- Fabric, Forge, and NeoForge registrations and break integrations are wired separately.

## Current gaps and risks

### High: external kind integrations are missing

**Impact: medium**

`ExternalConduitKind.createFrom` still returns `null`. Heat, chemical, essence, mana, AE2, and RS lanes render and connect topologically but cannot discover storages or transfer resources.

**Future work:** implement and test each optional-mod adapter against that mod's supported API, or hide its conduit item until a working adapter is available.

### High: client/server and multipart edge cases

**Impact: medium**

`ConduitItem.useOn` and `ConduitLayout` perform entity-blocking checks, but the placement and break paths should receive dedicated integration tests across adjacent clusters and entities. Network rebuild occurs once per server tick, but block changes that happen outside the injected `Level.setBlock` path may require explicit `blockChanged` calls.

**Future work:** add tests for placement, lane removal, connected-component rebuilding, chunk transitions, and block-state neighbor notifications.

### Medium: connection modes require configuration

**Impact: medium**

Every face defaults to Import for backward compatibility. A producer-to-consumer route therefore needs the destination face changed to Export. The click-to-cycle interaction works, but there is no dedicated settings screen, visual arm indicator, or filter UI.

**Future work:** add a settings screen and a visible mode indicator in-world; document the click behavior in user-facing content.

### Medium: platform coverage differs

**Impact: medium**

Fabric supports Fabric Transfer item and fluid storage, but has no energy adapter. Optional external kinds are also not connected, and Forge item handlers are block-entity based.

**Future work:** add a supported Fabric energy API integration, entity-backed inventories where supported, and external-kind adapters.

### Medium: persisted controls not yet applied

**Impact: medium**

Per-face Import/Export/None settings and priority are applied. `RedstoneMode` and filters are still dormant; filter serialization and implementations do not exist.

**Future work:** apply redstone state before transfer; implement and persist filters; define round-robin behavior when multiple exports have equal priority.

### Medium: filter infrastructure is incomplete

**Impact: medium**

`IFilter` and `INbt` are extension points, but no filter implementations or filter storage/serialization are present. They should not be treated as currently functioning filtering.

**Future work:** add a small set of filters (item/tag, fluid, redstone, and metadata-dependent where useful), persist filter instances on conduit parts, and apply them before extraction or insertion.

### Medium: external conduit types are placeholders

**Impact: medium**

Heat, chemical, essence, mana, AE2, and RS types are registered only when optional mods are loaded. `ExternalConduitKind.createFrom` always returns `null`, and no platform-specific external capability discovery exists.

**Future work:** implement mappings for each target mod or remove registrations until adapters exist. Register recipe and item assets only for types that have an adapter and retain a clear capability contract.

### Medium: Fabric energy is not implemented

**Impact: medium**

`FabricPlatformHelper.getEnergyCap` returns `null`; the Fabric build currently has no energy adapter. Fluid support uses Fabric transfer storage and is implemented.

**Future work:** add Fabric Energy API support or document energy as unsupported for Fabric in the same place user-facing metadata is generated.

### Low: package and API naming

**Impact: low**

The public API mixes `I` interfaces and abstract classes with concrete implementations, and public mutable fields such as `IConduit.side`, `mode`, `redstone`, and `network` expose internal state. The network manager has good thread comments but no formal API compatibility policy.

**Future work:** replace mutable public settings with typed accessors where possible, freeze network snapshots, and publish stable API packages only after the transfer implementation is settled.

## Future work plan

1. **Complete resource integrations**
   - Validate fluid extraction/insertion in each loader.
   - Implement Fabric energy support.
   - Add adapter implementations for optional external kinds one mod at a time.

2. **Add settings and filtering**
   - Add a side-aware network-part settings UI and visible mode indicator.
   - Persist filters in `ConduitBlockEntity`.
   - Implement `IFilter` matching and a tag/item whitelist/blacklist baseline.

3. **Strengthen correctness**
   - Add loader integration tests for capability discovery and partial transfers.
   - Add integration tests for placement/removal, chunk load/unload, and resource transfer.
   - Add repeated-transfer tests to catch duplication, starvation, and NBT drift.

4. **Complete user-facing metadata**
   - Translate conduit kinds and settings consistently.
   - Generate or verify recipes for all enabled types.
   - Document loader support and optional-mod requirements.

## Verification performed

The common module test task was executed successfully with JDK 21:

`.\gradlew.bat common:test --quiet`
