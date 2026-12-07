# Universal Conduits

**One compact, block-based conduit network for more of your modded Minecraft world.**

Universal Conduits is a feature-rich, fast, and extensible block transportation system for Minecraft 1.21. It combines items, fluids, and energy into a single multipart conduit block while keeping every network independent and efficient.

> The project is under active development. Loading and transfer behavior may change as more integrations are completed.

## Highlights

- **Compact:** Mix multiple conduit types in the same block and disconnect individual conduit links.
- **Fast:** Batched network rebuilds, cached topology, priority-based routing, and per-tick transfer limits keep transfers efficient.
- **Multiloader:** Shared implementation for Fabric, Forge, and NeoForge.
- **Extensible:** Registry-based conduit kinds and loader-specific storage adapters.
- **Compatible:** Designed to work with vanilla containers and popular modded storage and power systems.

## Supported resource types

| Type | Status |
| --- | --- |
| Items | Available |
| Fluids | Available |
| Energy | Available |
| Mekanism heat and chemicals | Reserved compatibility conduit kinds |
| Thaumcraft essence | Reserved compatibility conduit kind |
| Botania mana | Reserved compatibility conduit kind |
| Applied Energistics 2 | Reserved compatibility conduit kind |
| Refined Storage | Reserved compatibility conduit kind |

Reserved conduit kinds are registered when their corresponding mod is loaded. Their full cross-mod transfer integrations are part of the roadmap.

## How it works

Each conduit kind maintains its own network, even when two lanes share the same physical block. Matching conduit blocks connect together; adjacent storage blocks and machines become endpoints when they are placed next to a conduit face.

- `IMPORT` pulls resources from adjacent storage.
- `EXPORT` sends resources into adjacent storage.
- `NONE` disables a face.
- Export connections are processed by priority.

Place or add different conduit items to the same Multipart Conduit block to build dense, organized transfer clusters.

## Controls

- **Empty-hand right-click a conduit face:** cycle that face through `IMPORT`, `EXPORT`, and `NONE`.
- **Empty-hand right-click a conduit pipe end:** connect or disconnect it from the matching adjacent conduit.
- **Sneak + right-click with an empty hand:** remove the selected conduit lane.
- Ray-hit lane selection preserves the cluster model and keeps removal precise.

## Loader support

| Loader | Minecraft | Storage support |
| --- | --- | --- |
| Fabric | 1.21 | Fabric Transfer API for items and fluids |
| Forge | 1.21 | Forge item, fluid, and energy capabilities |
| NeoForge | 1.21 | NeoForge item, fluid, and energy capabilities |

Jade is optional and shows only the conduit lane under the crosshair, with abbreviated directions.

## Future plans

- **Cross-mod support:** Add real transfer adapters for Mekanism, Thaumcraft, Botania, Applied Energistics 2, Refined Storage, and additional mod ecosystems.
- **Filtering:** Define accepted resources for each face.
- **Redstone control:** Complete redstone modes and configurable activation rules.
- **Configuration:** Expose transfer limits, priorities, redstone settings, and balancing options in-game.
- **Automation and developer APIs:** Expand conduit-kind and storage-adapter APIs for third-party integrations.

## Building

Requirements:

- JDK 21
- A compatible Minecraft 1.21 mod environment

Build all loader variants:

```bash
./gradlew build
```

Windows:

```bat
gradlew.bat build
```

Build artifacts are generated in each loader module's `build/libs` directory:

- `fabric/build/libs`
- `forge/build/libs`
- `neoforge/build/libs`

## Project structure

- `common` - shared blocks, conduit APIs, network logic, rendering, and transfer model
- `fabric` - Fabric registry and Transfer API adapters
- `forge` - Forge capabilities and registration
- `neoforge` - NeoForge capabilities and registration
- `buildSrc` - shared Gradle conventions

See [ARCHITECTURE.md](ARCHITECTURE.md) for implementation details and extension guidance.

## Contributing

Contributions are welcome. For a new conduit kind or storage API:

1. Implement the shared or loader-specific storage interface.
2. Register the conduit kind or platform adapter.
3. Add textures, recipes, and language entries for any visible item.
4. Add transfer tests, including partial and rejected transfers.

## License

Universal Conduits is licensed under the [MIT License](LICENSE.txt).
