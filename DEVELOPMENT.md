# Moss2Cobble - Development Log & Porting Guide

## What We Built

Moss2Cobble is a NeoForge 1.21.1 mod that expands bonemeal moss spreading to configurable blocks. When bonemeal is used on a moss block, the mod can convert additional blocks (like cobblestone and polished stone variants) into moss, beyond what vanilla Minecraft allows.

### Architecture

```
com.moss2cobble/
├── Moss2Cobble.java          — @Mod entry point, config registration, cache invalidation
├── Moss2CobbleConfig.java    — ModConfigSpec: enabled, disableVanillaMoss, additionalBlocks, excludedBlocks
├── Moss2CobbleClient.java    — Client entry point for Configured mod config screen
├── MossSpreader.java         — Pure logic: spreading algorithm, block resolution, vegetation placement
└── mixin/
    └── MossBlockMixin.java   — Mixin into MossBlock.performBonemeal() (HEAD + TAIL injects)
```

### How It Works

Three modes of operation based on config:

| Config State | Behavior |
|---|---|
| `enabled=true`, `disableVanillaMoss=false`, no exclusions | **Additions only**: Vanilla `performBonemeal` runs normally, then TAIL inject adds extra blocks via `spreadAdditional()` |
| `enabled=true`, `disableVanillaMoss=true` or has exclusions | **Full control**: HEAD inject cancels vanilla, `spreadCustom()` replaces it entirely |
| `enabled=false` | No interference with vanilla |

### Vanilla Spreading Algorithm (replicated in MossSpreader)

The vanilla moss bonemeal algorithm works as follows:

1. **Pre-check**: Block above moss must be air
2. **Area selection**: X and Z offset independently chosen (50% chance each for 2 or 3), making a 5x5, 5x7, 7x5, or 7x7 rectangle centered on the moss
3. **Column probabilities**:
   - **Corners** (|x| == maxX AND |z| == maxZ): 0% — always skipped
   - **Edges** (|x| == maxX OR |z| == maxZ, not corner): 75% chance
   - **Interior**: 100% chance
4. **Vertical scan** per column: Start at mossY+1
   - If air: scan down up to 6 blocks for solid+air-above
   - If solid: scan up up to 4 blocks for solid+air-above
5. **Conversion**: Block converts to moss if it's in `#minecraft:moss_replaceable` (vanilla) or in our additional blocks list
6. **Vegetation**: 60% chance per converted moss block, with weighted selection:
   - Flowering Azalea: 4/96
   - Azalea: 7/96
   - Moss Carpet: 25/96
   - Short Grass: 50/96
   - Tall Grass: 10/96

### Config Options

| Key | Type | Default | Description |
|---|---|---|---|
| `enabled` | boolean | `true` | Toggle mod functionality |
| `disableVanillaMoss` | boolean | `false` | Disable ALL vanilla moss bonemeal spreading |
| `additionalBlocks` | list | cobblestone, polished_andesite, polished_diorite, polished_granite | Extra blocks that can be mossified |
| `excludedBlocks` | list | (empty) | Vanilla moss_replaceable blocks to exclude from conversion |

Config type: `COMMON` (synced via Configured mod for in-game editing, but not per-world).

### Key Design Decisions

1. **Mixin over Events**: `PlayerInteractEvent.RightClickBlock` only covers player interactions, not dispensers. Mixin on `MossBlock.performBonemeal()` catches both.

2. **HEAD+TAIL dual inject**: Allows the "additions only" mode (default) to let vanilla handle vegetation + its own blocks, while we only add extras. This preserves azalea/moss carpet/grass placement without replicating vanilla's vegetation logic.

3. **Config as COMMON, not SERVER**: Simpler for a mod like this. No per-world overrides needed. The Configured mod integration allows in-game editing.

4. **configuredBackground in mods.toml**: Sets the moss block texture as the config screen background for the Configured mod.

---

## Porting Guide

### Layer Separation for Portability

The codebase has a natural split between **portable** and **platform-specific** code:

| File | Portability | Notes |
|---|---|---|
| `MossSpreader.java` | **Mostly portable** | Uses only `net.minecraft` classes. Only dependency on NeoForge is `Moss2CobbleConfig` for reading config, and `Moss2Cobble.LOGGER`. Abstract these two and the class is fully portable. |
| `Moss2CobbleConfig.java` | **Platform-specific** | Uses `ModConfigSpec` (NeoForge). Fabric would use Cloth Config or YACL. |
| `Moss2Cobble.java` | **Platform-specific** | `@Mod`, `IEventBus`, `ModContainer` are NeoForge. |
| `Moss2CobbleClient.java` | **Platform-specific** | `ConfigurationScreen` is NeoForge's. Fabric uses ModMenu + Cloth Config. |
| `MossBlockMixin.java` | **Semi-portable** | Mixin code is nearly identical across loaders. Only the config access (`Moss2CobbleConfig.ENABLED.get()`) needs abstraction. |

### Porting to Fabric 1.21.1

**Estimated effort: Medium** (1-2 days for someone familiar with Fabric)

What changes:

1. **Project setup**: Use Fabric template / Loom. Different `build.gradle`, `fabric.mod.json` instead of `neoforge.mods.toml`.

2. **Config**: Replace `ModConfigSpec` with **Cloth Config** (most common Fabric config lib) or **YACL**.
   - Define same 4 options: `enabled`, `disableVanillaMoss`, `additionalBlocks`, `excludedBlocks`
   - Cloth Config serializes to JSON by default (not TOML). Consider **TOML** via NightConfig if you want config file compatibility between loaders.

3. **Entry point**: Replace `@Mod` with `ModInitializer`:
   ```java
   public class Moss2Cobble implements ModInitializer {
       @Override
       public void onInitialize() { ... }
   }
   ```

4. **Mixin**: Nearly identical. The `performBonemeal` method signature in Fabric is the same (it's a vanilla method). Only change: replace `Moss2CobbleConfig.ENABLED.get()` calls with whatever Fabric config accessor you use.

5. **Config screen**:
   - Add **ModMenu** dependency for config button in mod list
   - Use Cloth Config's screen builder, or YACL's screen builder
   - No `configuredBackground` in `fabric.mod.json` (that's NeoForge/Configured-specific). Cloth Config handles its own theming.

6. **Mixins JSON**: Create `moss2cobble.mixins.json` in the same location. Same content, same refmap.

7. **fabric.mod.json** skeleton:
   ```json
   {
     "schemaVersion": 1,
     "id": "moss2cobble",
     "version": "${version}",
     "name": "Moss2Cobble",
     "entrypoints": {
       "main": ["com.moss2cobble.Moss2Cobble"],
       "client": ["com.moss2cobble.Moss2CobbleClient"],
       "modmenu": ["com.moss2cobble.Moss2CobbleModMenu"]
     },
     "mixins": ["moss2cobble.mixins.json"],
     "depends": {
       "minecraft": "~1.21.1",
       "fabricloader": ">=0.16.0"
     }
   }
   ```

8. **Block names**: In Fabric 1.21.1, `ResourceLocation` is `Identifier`, and `BuiltInRegistries` is `Registries`. These are mapping differences only.

### Porting to NeoForge 1.21.x (other 1.21 versions)

**Estimated effort: Low per version** (hours, not days)

The 1.21.x line (1.21, 1.21.1, 1.21.2, 1.21.3, 1.21.4) shares most API surface. Checklist per version:

| What to check | Why it might break |
|---|---|
| `MossBlock.performBonemeal` signature | Method parameters may change between minor versions |
| `BlockTags.MOSS_REPLACEABLE` | Tag name/registration could shift |
| `ModConfigSpec` API | Stable within NeoForge 1.21.x line, but verify |
| Mixin target `net.minecraft.world.level.block.MossBlock` | Class may be remapped differently per mapping version |
| `RandomSource` | Was `Random` in older versions. 1.21+ uses `RandomSource` |
| `DoublePlantBlock.HALF` | Tall grass block placement could change |
| `Blocks.SHORT_GRASS` vs `Blocks.GRASS` | Renamed between versions (1.20.x uses `GRASS`, 1.21+ uses `SHORT_GRASS`) |
| `ResourceLocation.parse()` vs `new ResourceLocation()` | 1.21.1 uses `.parse()`, older versions use constructor |

**Recommended approach**: Maintain a `common/` module with `MossSpreader.java` (abstracted from config), and per-version modules that only contain the entry point, config, and mixin.

### Porting to 1.20.1

**Estimated effort: Medium-High** (2-3 days)

1.20.1 is significantly different:

| Area | 1.20.1 | 1.21.1 |
|---|---|---|
| Forge (not NeoForge) | `net.minecraftforge` | `net.neoforged` |
| Config | `ForgeConfigSpec` | `ModConfigSpec` (same NightConfig, different wrapper) |
| Random | `Random` (java util) | `RandomSource` |
| Grass block | `Blocks.GRASS` | `Blocks.SHORT_GRASS` |
| Tall grass | `Blocks.TALL_GRASS` (same name, different block) | `Blocks.TALL_GRASS` |
| ResourceLocation | `new ResourceLocation()` | `ResourceLocation.parse()` |
| Registries | `ForgeRegistries` | `BuiltInRegistries` |
| Mixin plugin | Forge's Mixin subsystem | NeoForge's Mixin subsystem (same SpongePowered Mixin, different config) |
| Block tags | Same concept, may have different internal names | Same |
| MossBlock.performBonemeal | Check signature — may use `ServerLevel` + `Random` + `BlockPos` + `BlockState` | Similar but with `RandomSource` |

**Key steps for 1.20.1**:
1. Use Forge MDK (not NeoForge MDK)
2. Replace all `net.neoforged` imports with `net.minecraftforge`
3. Replace `RandomSource` with `Random`
4. Replace `ResourceLocation.parse()` with `new ResourceLocation()`
5. Replace `BuiltInRegistries.BLOCK` with `ForgeRegistries.BLOCKS`
6. Replace `Blocks.SHORT_GRASS` with `Blocks.GRASS`
7. Verify `MossBlock.performBonemeal` signature matches
8. Use ForgeConfigSpec instead of ModConfigSpec (nearly identical API)
9. Test thoroughly — moss spreading behavior may differ slightly

### Using Architectury for Multi-Loader

**What Architectury gives you**: A common module that compiles against an abstract API, with per-loader modules that only contain loader-specific bootstrap code.

**For Moss2Cobble specifically**, Architectury is **overkill** for a mod this small. The core logic (`MossSpreader.java`) is ~220 lines and already mostly portable. The platform-specific code is <100 lines per loader. Architectury adds build complexity (3 modules, platform-specific build scripts, API surface) that isn't worth it for ~4 config fields and 1 mixin.

**Recommendation**: Maintain separate branches/repos per loader/version instead of Architectury, unless you plan to support 3+ loader-version combinations simultaneously.

### Abstracting for Portability

To make `MossSpreader` fully portable, abstract two things into a config interface:

```java
// In common module:
public interface Moss2CobbleConfigAccess {
    boolean isEnabled();
    boolean isDisableVanillaMoss();
    Set<Block> getAdditionalBlocks();
    Set<Block> getExcludedBlocks();
    void invalidateCache();
}
```

Then `MossSpreader` takes this interface instead of referencing `Moss2CobbleConfig` directly. Each loader provides its own implementation.

---

## Default Blocks Reference

Vanilla `#minecraft:moss_replaceable` blocks in 1.21.1:
- Stone, Deepslate, Andesite, Diorite, Granite, Tuff
- Dirt, Grass Block, Podzol, Mycelium, Rooted Dirt, Coarse Dirt
- Cave Vines (hangs from ceilings, grows with moss)

Moss2Cobble additional defaults:
- Cobblestone
- Polished Andesite
- Polished Diorite
- Polished Granite

---

## Build & Run Commands

```bash
# Build the mod JAR
.\gradlew build

# Run client for testing
.\gradlew runClient

# Run server for testing
.\gradlew runServer

# Generate data (tags, etc.)
.\gradlew runData
```

JAR output: `build/libs/moss2cobble-1.0.0.jar`