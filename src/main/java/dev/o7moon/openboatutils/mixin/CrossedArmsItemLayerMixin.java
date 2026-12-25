package dev.o7moon.openboatutils.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.o7moon.openboatutils.BoatTransparency;
//? >= 1.21.9 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.SubmitNodeCollector;
*///? } else {
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
//? }
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
//? >= 1.21.4 {
/*import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
*///? } else {
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//? }
import org.spongepowered.asm.mixin.Mixin;

// What villagers hold.
@Mixin(CrossedArmsItemLayer.class)
public class CrossedArmsItemLayerMixin {
    //? >= 1.21.9 {
    /*@WrapMethod(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HoldingEntityRenderState;FF)V")
    private void openboatutils$transparentItem(PoseStack poseStack, SubmitNodeCollector collector, int light, HoldingEntityRenderState state, float yRot, float xRot, Operation<Void> original) {
        BoatTransparency.begin(state);
        try {
            original.call(poseStack, collector, light, state, yRot, xRot);
        } finally {
            BoatTransparency.end();
        }
    }
    *///? } else if >= 1.21.4 {
    /*@ModifyVariable(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/HoldingEntityRenderState;FF)V", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource openboatutils$transparentItem(MultiBufferSource source, PoseStack poseStack, MultiBufferSource original, int light, HoldingEntityRenderState state) {
        return BoatTransparency.apply(source, state);
    }
    *///? } else {
    @ModifyVariable(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource openboatutils$transparentItem(MultiBufferSource source, PoseStack poseStack, MultiBufferSource original, int light, LivingEntityRenderState state) {
        return BoatTransparency.apply(source, state);
    }
    //? }
}
