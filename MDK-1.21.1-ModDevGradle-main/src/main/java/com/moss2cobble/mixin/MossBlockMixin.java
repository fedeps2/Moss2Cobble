package com.moss2cobble.mixin;

import com.moss2cobble.Moss2Cobble;
import com.moss2cobble.Moss2CobbleConfig;
import com.moss2cobble.MossSpreader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.MossBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin into MossBlock to handle bonemeal spreading for both player and dispenser sources.
 *
 * Three modes of operation:
 * 1. Additions only (default): Vanilla spreading runs, then additional blocks are converted
 * 2. disableVanillaMoss or excludedBlocks: Vanilla spreading is cancelled, custom logic runs
 * 3. Mod disabled: No interference, vanilla handles everything
 */
@Mixin(MossBlock.class)
public class MossBlockMixin {

    /**
     * Injected at the HEAD of performBonemeal to cancel vanilla spreading when full control is needed.
     * When disableVanillaMoss is true or excludedBlocks is non-empty, we take over spreading entirely.
     */
    @Inject(method = "performBonemeal", at = @At("HEAD"), cancellable = true)
    private void moss2cobble$onPerformBonemealHead(ServerLevel level, RandomSource random,
                                                    BlockPos pos, BlockState state, CallbackInfo ci) {
        boolean enabled = Moss2CobbleConfig.ENABLED.get();
        boolean disableVanilla = Moss2CobbleConfig.DISABLE_VANILLA_MOSS.get();

        if (!enabled) {
            if (disableVanilla) {
                ci.cancel();
            }
            return;
        }

        boolean hasExclusions = !MossSpreader.getExcludedBlocks().isEmpty();
        boolean needFullControl = disableVanilla || hasExclusions;

        if (needFullControl) {
            ci.cancel();
            boolean includeVanilla = !disableVanilla;
            boolean spreadAny = MossSpreader.spreadCustom(level, pos, random, includeVanilla);
            if (spreadAny) {
                level.playSound(null, pos,
                        net.minecraft.sounds.SoundEvents.BONE_MEAL_USE,
                        net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        15, 0.5D, 0.5D, 0.5D, 0.01D);
            }
        }
    }

    /**
     * Injected at the TAIL of performBonemeal to add additional blocks after vanilla spreading.
     * Only runs when the mod is enabled, vanilla is not disabled, and there are no exclusions.
     */
    @Inject(method = "performBonemeal", at = @At("TAIL"))
    private void moss2cobble$onPerformBonemealTail(ServerLevel level, RandomSource random,
                                                     BlockPos pos, BlockState state, CallbackInfo ci) {
        if (!Moss2CobbleConfig.ENABLED.get()) return;
        if (Moss2CobbleConfig.DISABLE_VANILLA_MOSS.get()) return;
        if (!MossSpreader.getExcludedBlocks().isEmpty()) return;

        MossSpreader.spreadAdditional(level, pos, random);
    }
}