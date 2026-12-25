package dev.o7moon.openboatutils.mixin;

import dev.o7moon.openboatutils.TransparentRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public class EntityRenderStateMixin implements TransparentRenderState {
    @Unique private float openBoatUtils$transparency = 0f;

    @Override
    public float openBoatUtils$getTransparency() {
        return openBoatUtils$transparency;
    }

    @Override
    public void openBoatUtils$setTransparency(float transparency) {
        openBoatUtils$transparency = transparency;
    }
}
