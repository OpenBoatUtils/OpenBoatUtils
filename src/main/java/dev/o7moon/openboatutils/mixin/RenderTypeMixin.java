package dev.o7moon.openboatutils.mixin;

import dev.o7moon.openboatutils.BoatTransparency;
//? >= 1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///? } else {
import net.minecraft.client.renderer.RenderType;
//? }
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// The opaque types can't blend, so remember their texture to be able to swap in a translucent type.
//? >= 1.21.11 {
/*@Mixin(RenderTypes.class)
*///? } else {
@Mixin(RenderType.class)
//? }
public class RenderTypeMixin {
    @Inject(
            method = {
                    "entitySolid",
                    "armorCutoutNoCull",
                    //? >= 26.3 {
                    /*"entitySolidGlint",
                    "armorCutoutNoCullGlint",
                    *///? } else {
                    "createArmorDecalCutoutNoCull",
                    //? }
                    //? >= 26.1 {
                    /*"entityCutoutCull"
                    *///? } else {
                    "entityCutout"
                    //? }
            },
            at = @At("RETURN")
    )
    private static void openboatutils$rememberTexture(ResourceLocation texture, CallbackInfoReturnable<RenderType> cir) {
        BoatTransparency.rememberTexture(cir.getReturnValue(), texture);
    }

    @Inject(
            method = {
                    //? >= 26.3 {
                    /*"armorTrim",
                    *///? }
                    //? >= 26.1 {
                    /*"entityCutout(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/rendertype/RenderType;",
                    "entityCutoutZOffset(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/rendertype/RenderType;"
                    *///? } else if >= 1.21.11 {
                    /*"entityCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/rendertype/RenderType;",
                    "entityCutoutNoCullZOffset(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/rendertype/RenderType;"
                    *///? } else {
                    "entityCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/RenderType;",
                    "entityCutoutNoCullZOffset(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/RenderType;"
                    //? }
            },
            at = @At("RETURN")
    )
    private static void openboatutils$rememberTexture(ResourceLocation texture, boolean flag, CallbackInfoReturnable<RenderType> cir) {
        BoatTransparency.rememberTexture(cir.getReturnValue(), texture);
    }
}
