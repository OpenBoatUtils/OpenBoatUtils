package dev.o7moon.openboatutils.mixin;

//? >= 1.21.9 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.o7moon.openboatutils.BoatTransparency;
import net.minecraft.client.renderer.SubmitNodeCollection;
//? >= 1.21.11 {
/^import net.minecraft.client.renderer.rendertype.RenderType;
^///? } else {
import net.minecraft.client.renderer.RenderType;
//? }
import net.minecraft.client.renderer.item.ItemStackRenderState;
//? >= 26.3 {
/^import net.minecraft.client.resources.model.geometry.ItemQuads;
^///? } else if >= 26.1 {
/^import net.minecraft.client.resources.model.geometry.BakedQuad;
^///? } else {
import net.minecraft.client.renderer.block.model.BakedQuad;
//? }
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(SubmitNodeCollection.class)
public class SubmitNodeCollectionMixin {
    //? >= 26.2 {
    /^@Inject(method = "submitModel", at = @At("HEAD"), cancellable = true)
    ^///? } else {
    @Inject(method = {"submitModel", "submitModelPart"}, at = @At("HEAD"), cancellable = true)
    //? }
    private void openboatutils$skipInvisible(CallbackInfo ci, @Local(argsOnly = true) RenderType renderType) {
        if (BoatTransparency.isInvisible() && !BoatTransparency.isWaterMask(renderType)) ci.cancel();
    }

    //? >= 26.2 {
    /^@ModifyVariable(method = "submitModel", at = @At("HEAD"), argsOnly = true)
    ^///? } else {
    @ModifyVariable(method = {"submitModel", "submitModelPart"}, at = @At("HEAD"), argsOnly = true)
    //? }
    private RenderType openboatutils$translucentType(RenderType renderType) {
        return BoatTransparency.translucent(renderType);
    }

    // the tint, after the light and the overlay coordinates
    //? >= 26.2 {
    /^@ModifyVariable(method = "submitModel", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    ^///? } else {
    @ModifyVariable(method = {"submitModel", "submitModelPart"}, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    //? }
    private int openboatutils$translucentTint(int tint) {
        return BoatTransparency.tint(tint);
    }

    @WrapMethod(method = "submitItem")
    //? >= 26.3 {
    /^private void openboatutils$translucentItem(PoseStack poseStack, ItemDisplayContext displayContext, int light, int overlay, int outlineColor, int[] tints, ItemQuads quads, ItemStackRenderState.FoilType foilType, Operation<Void> original) {
        if (BoatTransparency.isInvisible()) return;

        // the glint would make the item opaque again
        original.call(poseStack, displayContext, light, overlay, outlineColor, BoatTransparency.tints(tints), BoatTransparency.quads(quads, tints.length), BoatTransparency.isTransparent() ? ItemStackRenderState.FoilType.NONE : foilType);
    }
    ^///? } else if >= 26.1 {
    /^private void openboatutils$translucentItem(PoseStack poseStack, ItemDisplayContext displayContext, int light, int overlay, int outlineColor, int[] tints, List<BakedQuad> quads, ItemStackRenderState.FoilType foilType, Operation<Void> original) {
        if (BoatTransparency.isInvisible()) return;

        original.call(poseStack, displayContext, light, overlay, outlineColor, BoatTransparency.tints(tints), BoatTransparency.quads(quads, tints.length), foilType);
    }
    ^///? } else {
    private void openboatutils$translucentItem(PoseStack poseStack, ItemDisplayContext displayContext, int light, int overlay, int outlineColor, int[] tints, List<BakedQuad> quads, RenderType renderType, ItemStackRenderState.FoilType foilType, Operation<Void> original) {
        if (BoatTransparency.isInvisible()) return;

        original.call(poseStack, displayContext, light, overlay, outlineColor, BoatTransparency.tints(tints), BoatTransparency.quads(quads, tints.length), BoatTransparency.translucent(renderType), foilType);
    }
    //? }
}
*///? }
