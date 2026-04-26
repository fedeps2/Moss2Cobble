package com.moss2cobble;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public class MossSpreader {

    private static Set<Block> cachedAdditionalBlocks = null;
    private static Set<Block> cachedExcludedBlocks = null;

    private static final int WEIGHT_FLOWERING_AZALEA = 4;
    private static final int WEIGHT_AZALEA = 7;
    private static final int WEIGHT_MOSS_CARPET = 25;
    private static final int WEIGHT_GRASS = 50;
    private static final int WEIGHT_TALL_GRASS = 10;
    private static final int TOTAL_VEGETATION_WEIGHT = 96;

    /**
     * Spreads moss to additional (non-vanilla) blocks around the given position.
     * Uses the same rectangular pattern as vanilla moss bonemeal spreading:
     * inner rectangle always converts, outer ring has 75% chance, corners 0%.
     * Vertical scan matches vanilla: from moss_y+1, scan down if air, up if solid.
     */
    public static void spreadAdditional(ServerLevel level, BlockPos pos, RandomSource random) {
        Set<Block> additionalBlocks = getAdditionalBlocks();
        if (additionalBlocks.isEmpty()) return;

        if (!level.getBlockState(pos.above()).isAir()) return;

        int maxXOffset = random.nextBoolean() ? 2 : 3;
        int maxZOffset = random.nextBoolean() ? 2 : 3;

        for (int x = -maxXOffset; x <= maxXOffset; x++) {
            for (int z = -maxZOffset; z <= maxZOffset; z++) {
                if (shouldSkipColumn(x, z, maxXOffset, maxZOffset, random)) continue;

                BlockPos targetPos = findTargetInColumn(level, pos.getX() + x, pos.getY(), pos.getZ() + z);
                if (targetPos == null) continue;

                BlockState targetState = level.getBlockState(targetPos);
                if (additionalBlocks.contains(targetState.getBlock())) {
                    level.setBlockAndUpdate(targetPos, Blocks.MOSS_BLOCK.defaultBlockState());
                    placeVegetation(level, targetPos, random);
                }
            }
        }
    }

    /**
     * Performs full custom moss spreading, replacing vanilla logic entirely.
     * Used when disableVanillaMoss is true or excludedBlocks is non-empty.
     * Replicates vanilla spreading pattern with exclusions and additions.
     *
     * @param includeVanilla if true, also spread to vanilla moss_replaceable blocks
     * @return true if at least one block was converted
     */
    public static boolean spreadCustom(ServerLevel level, BlockPos pos, RandomSource random,
                                        boolean includeVanilla) {
        Set<Block> additionalBlocks = getAdditionalBlocks();
        Set<Block> excludedBlocks = getExcludedBlocks();

        if (!level.getBlockState(pos.above()).isAir()) return false;

        int maxXOffset = random.nextBoolean() ? 2 : 3;
        int maxZOffset = random.nextBoolean() ? 2 : 3;

        boolean spreadAny = false;

        for (int x = -maxXOffset; x <= maxXOffset; x++) {
            for (int z = -maxZOffset; z <= maxZOffset; z++) {
                if (shouldSkipColumn(x, z, maxXOffset, maxZOffset, random)) continue;

                BlockPos targetPos = findTargetInColumn(level, pos.getX() + x, pos.getY(), pos.getZ() + z);
                if (targetPos == null) continue;

                BlockState targetState = level.getBlockState(targetPos);
                Block block = targetState.getBlock();

                if (excludedBlocks.contains(block)) continue;

                boolean shouldConvert = additionalBlocks.contains(block);
                if (!shouldConvert && includeVanilla) {
                    shouldConvert = targetState.is(BlockTags.MOSS_REPLACEABLE);
                }

                if (shouldConvert) {
                    level.setBlockAndUpdate(targetPos, Blocks.MOSS_BLOCK.defaultBlockState());
                    spreadAny = true;
                    placeVegetation(level, targetPos, random);
                }
            }
        }

        return spreadAny;
    }

    /**
     * Determines if a column position should be skipped based on vanilla's pattern:
     * - Corners (|x| == maxXOffset && |z| == maxZOffset): 0% chance, always skip
     * - Edges (|x| == maxXOffset || |z| == maxZOffset, but not corner): 75% chance to keep
     * - Interior: 100% chance, always keep
     */
    private static boolean shouldSkipColumn(int x, int z, int maxXOffset, int maxZOffset, RandomSource random) {
        int absX = Math.abs(x);
        int absZ = Math.abs(z);
        boolean isCorner = absX == maxXOffset && absZ == maxZOffset;
        boolean isEdge = absX == maxXOffset || absZ == maxZOffset;

        if (isCorner) return true;
        if (isEdge) return random.nextFloat() >= 0.75F;
        return false;
    }

    /**
     * Finds a suitable block to convert in a vertical column.
     * Matches vanilla's vertical scan algorithm:
     * - Start at y = mossY + 1
     * - If air: scan downward up to 6 blocks for a solid block with air above
     * - If solid: scan upward up to 4 blocks for a solid block with air above
     */
    private static BlockPos findTargetInColumn(ServerLevel level, int columnX, int mossY, int columnZ) {
        int scanStartY = mossY + 1;
        BlockState startState = level.getBlockState(new BlockPos(columnX, scanStartY, columnZ));

        if (startState.isAir()) {
            for (int dy = 0; dy < 6; dy++) {
                int checkY = scanStartY - dy;
                BlockPos checkPos = new BlockPos(columnX, checkY, columnZ);
                BlockState checkState = level.getBlockState(checkPos);
                if (!checkState.isAir() && level.getBlockState(checkPos.above()).isAir()) {
                    return checkPos;
                }
            }
        } else {
            for (int dy = 0; dy < 4; dy++) {
                int checkY = scanStartY + dy;
                BlockPos checkPos = new BlockPos(columnX, checkY, columnZ);
                BlockState checkState = level.getBlockState(checkPos);
                if (!checkState.isAir() && level.getBlockState(checkPos.above()).isAir()) {
                    return checkPos;
                }
            }
        }

        return null;
    }

    /**
     * Places vegetation on top of a newly mossified block, matching vanilla weights:
     * 4/96 flowering azalea, 7/96 azalea, 25/96 moss carpet, 50/96 grass, 10/96 tall grass.
     * Only places vegetation if there is air above and a 60% random chance passes.
     */
    private static void placeVegetation(ServerLevel level, BlockPos mossPos, RandomSource random) {
        if (random.nextFloat() >= 0.6F) return;

        BlockPos abovePos = mossPos.above();
        if (!level.getBlockState(abovePos).isAir()) return;

        int roll = random.nextInt(TOTAL_VEGETATION_WEIGHT);
        BlockState vegetation;

        if (roll < WEIGHT_FLOWERING_AZALEA) {
            vegetation = Blocks.FLOWERING_AZALEA.defaultBlockState();
        } else if (roll < WEIGHT_FLOWERING_AZALEA + WEIGHT_AZALEA) {
            vegetation = Blocks.AZALEA.defaultBlockState();
        } else if (roll < WEIGHT_FLOWERING_AZALEA + WEIGHT_AZALEA + WEIGHT_MOSS_CARPET) {
            vegetation = Blocks.MOSS_CARPET.defaultBlockState();
        } else if (roll < WEIGHT_FLOWERING_AZALEA + WEIGHT_AZALEA + WEIGHT_MOSS_CARPET + WEIGHT_GRASS) {
            vegetation = Blocks.SHORT_GRASS.defaultBlockState();
        } else {
            if (!level.getBlockState(abovePos.above()).isAir()) return;
            level.setBlockAndUpdate(abovePos, Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(abovePos.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
            return;
        }

        level.setBlockAndUpdate(abovePos, vegetation);
    }

    public static Set<Block> getAdditionalBlocks() {
        if (cachedAdditionalBlocks == null) {
            cachedAdditionalBlocks = resolveBlockList(Moss2CobbleConfig.ADDITIONAL_BLOCKS.get());
        }
        return cachedAdditionalBlocks;
    }

    public static Set<Block> getExcludedBlocks() {
        if (cachedExcludedBlocks == null) {
            cachedExcludedBlocks = resolveBlockList(Moss2CobbleConfig.EXCLUDED_BLOCKS.get());
        }
        return cachedExcludedBlocks;
    }

    public static void invalidateCache() {
        cachedAdditionalBlocks = null;
        cachedExcludedBlocks = null;
    }

    private static Set<Block> resolveBlockList(List<? extends String> names) {
        Set<Block> blocks = new HashSet<>();
        for (String name : names) {
            ResourceLocation loc = ResourceLocation.parse(name);
            if (BuiltInRegistries.BLOCK.containsKey(loc)) {
                blocks.add(BuiltInRegistries.BLOCK.get(loc));
            } else {
                Moss2Cobble.LOGGER.warn("Unknown block in config: {}", name);
            }
        }
        return blocks;
    }
}