package dev.o7moon.openboatutils.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.o7moon.openboatutils.BoatTransparency;
//? >= 1.21.9 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//? >= 26.1 {
/^import net.minecraft.client.renderer.state.level.CameraRenderState;
^///? } else {
import net.minecraft.client.renderer.state.CameraRenderState;
//? }
*///? } else {
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
//? }
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    //? >= 1.21.9 {
    /*//? >= 26.1 {
    /^@WrapMethod(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V")
    ^///? } else {
    @WrapMethod(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V")
    //? }
    private void openboatutils$transparentPlayer(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraRenderState, Operation<Void> original) {
        if (!(state instanceof AvatarRenderState)) {
            original.call(state, poseStack, collector, cameraRenderState);
            return;
        }

        BoatTransparency.begin(state);
        try {
            original.call(state, poseStack, collector, cameraRenderState);
        } finally {
            BoatTransparency.end();
        }
    }
    *///? } else {
    @ModifyVariable(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource openboatutils$transparentPlayer(MultiBufferSource source, LivingEntityRenderState state) {
        return state instanceof PlayerRenderState ? BoatTransparency.apply(source, state) : source;
    }
    //? }
}
