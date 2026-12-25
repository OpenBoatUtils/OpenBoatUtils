package dev.o7moon.openboatutils.mixin;

import dev.o7moon.openboatutils.BoatTransparency;
import dev.o7moon.openboatutils.TransparentRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void populateTransparency(Entity entity, EntityRenderState state, float tickDelta, CallbackInfo ci) {
        ((TransparentRenderState) state).openBoatUtils$setTransparency(BoatTransparency.of(entity));
    }
}
