package dev.o7moon.openboatutils.mixin;

//? if < 1.21.9 || = 1.21.11 {
import dev.o7moon.openboatutils.BoatTranslucentAccess;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
//? >= 1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///? } else {
import net.minecraft.client.renderer.RenderType;
//? }
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BoatRenderer.class)
public abstract class BoatRendererMixin implements BoatTranslucentAccess {

    @Unique
    private RenderType openboatutils$translucent;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void openboatutils$initTranslucent(EntityRendererProvider.Context context, ModelLayerLocation layer, CallbackInfo ci) {
        ResourceLocation texture = layer.model().withPath(p -> "textures/entity/" + p + ".png");
        //? >= 1.21.11 {
        /*this.openboatutils$translucent = RenderTypes.entityTranslucent(texture);
        *///? } else {
        this.openboatutils$translucent = RenderType.entityTranslucent(texture);
        //? }
    }

    @Override
    public RenderType openboatutils$getTranslucentRenderType() {
        return this.openboatutils$translucent;
    }
}
//? }