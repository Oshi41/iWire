# iWire (Intelligent Wire)

**Compact, block-based wire lanes for modded Minecraft.**

Intelligent Wire combines multiple resource-type lanes in one block for Minecraft 1.21. Matching lanes connect between neighboring wire blocks; machine connections and resource transfer are not available yet.

> The project is under active development. Loading and transfer behavior may change as more integrations are completed.

## Highlights

- **Compact:** Mix multiple wire types in the same block and disconnect individual wire links.
- **Consistent:** Every wire has the same 1.6-pixel diameter and keeps its assigned lane, regardless of neighboring wires.
- **Multiloader:** Shared implementation for Fabric, Forge, and NeoForge.
- **Extensible:** Registry-based wire kinds and loader-specific storage adapters.

## Supported resource types

| Type | Status |
| --- | --- |
| Items | Available |
| Fluids | Available |
| Energy | Available |
| Mekanism heat and chemicals | Reserved compatibility wire kinds |
| Thaumcraft essence | Reserved compatibility wire kind |
| Botania mana | Reserved compatibility wire kind |
| Applied Energistics 2 | Reserved compatibility wire kind |
| Refined Storage | Reserved compatibility wire kind |

Wire lanes are available, but machine connections and transfers are not currently enabled.

## How it works

Each wire kind maintains an independent network. Matching lanes connect automatically to the same reserved position in neighboring wire blocks. Each lane stays in its predefined place and never changes size when wires are added or removed.

Place or add different wire items to the same Multipart Wire block to build dense, organized transfer clusters.

Built-in lane positions are fixed in the nine-by-nine slot grid. The table shows each lane's `(x, y, z)` slot index; its pixel center on each axis is `0.96 + index * 1.76`. This spreads the lanes across the block while keeping 0.16 pixels of clearance between adjacent 1.6-pixel wires:

| Wire | Center |
| --- | --- |
| ME (AE2) | `(0, 0, 0)` |
| Chemical | `(1, 4, 5)` |
| Energy | `(2, 8, 1)` |
| Essence | `(3, 3, 6)` |
| Fluid | `(4, 7, 2)` |
| Heat | `(5, 2, 7)` |
| Item | `(6, 6, 3)` |
| Mana | `(7, 1, 8)` |
| Refined Storage | `(8, 5, 4)` |

Third-party wire kinds receive stable positions from the remaining slots in sorted resource-ID order. The grid supports up to 81 wire types.

## Controls

- **Empty-hand right-click a wire end:** disconnect it from the matching adjacent wire; right-click again to reconnect.
- **Sneak + right-click with an empty hand:** remove the selected wire lane.
- Ray-hit lane selection preserves the cluster model and keeps removal precise.

## Loader support

| Loader | Minecraft | Storage support |
| --- | --- | --- |
| Fabric | 1.21 | Fabric Transfer API for items and fluids |
| Forge | 1.21 | Forge item, fluid, and energy capabilities |
| NeoForge | 1.21 | NeoForge item, fluid, and energy capabilities |

These loader storage adapters are not connected to wire lanes yet. Jade is optional and shows only the wire lane under the crosshair, with abbreviated directions.

## Future plans

- **Machine connections and transfers:** Connect wire networks to inventories and other compatible storage.
- **Developer APIs:** Expand wire-kind support for third-party integrations.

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

- `common` - shared blocks, wire APIs, network logic, rendering, and transfer model
- `fabric` - Fabric registry and Transfer API adapters
- `forge` - Forge capabilities and registration
- `neoforge` - NeoForge capabilities and registration
- `buildSrc` - shared Gradle conventions

See [ARCHITECTURE.md](docs/ARCHITECTURE.md) for implementation details and extension guidance.

## Contributing

Contributions are welcome. For a new wire kind or storage API:

1. Implement the shared or loader-specific storage interface.
2. Register the wire kind or platform adapter.
3. Add textures, recipes, and language entries for any visible item.
4. Add transfer tests, including partial and rejected transfers.

## License

Intelligent Wire is licensed under the [MIT License](LICENSE.txt).
