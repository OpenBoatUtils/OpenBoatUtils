package dev.o7moon.openboatutils.mixin;

import dev.o7moon.openboatutils.GetNearbySetting;
import dev.o7moon.openboatutils.ISettingContext;
import dev.o7moon.openboatutils.OpenBoatUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SlimeBlock.class)
public class SlimeBlockMixin {
    // id and tickCount of the driven boat at the last stepOn call
    @Unique
    private static int openboatutils$lastStepBoat = -1;
    @Unique
    private static int openboatutils$lastStepTick = -1;

    // 1.21.1 called stepOn once per tick, 1.21.3+ calls it twice: only the first call in a tick counts
    @Inject(method = "stepOn", at = @At("HEAD"), cancellable = true)
    private void slimeCompatibility(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo ci) {
        // GetNearbySetting is only implemented by boats
        if (!level.isClientSide() || !(entity instanceof GetNearbySetting)) return;
        var player = Minecraft.getInstance().player;
        if (player == null || entity != player.getVehicle()) return;

        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();
        if (context == null || !context.hasSlimeCompatibility()) return;

        if (entity.getId() == openboatutils$lastStepBoat && entity.tickCount == openboatutils$lastStepTick) ci.cancel();
        openboatutils$lastStepBoat = entity.getId();
        openboatutils$lastStepTick = entity.tickCount;
    }
}
