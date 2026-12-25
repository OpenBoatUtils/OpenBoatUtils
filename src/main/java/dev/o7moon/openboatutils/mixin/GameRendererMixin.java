package dev.o7moon.openboatutils.mixin;

//? < 26.1 {
import dev.o7moon.openboatutils.OpenBoatUtils;
import io.github.openboatutils.protocol.FovMode;
import io.github.openboatutils.protocol.channels.OBUSettingsPacket;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void openboatutils$hookFov(Camera camera, float f, boolean bl, CallbackInfoReturnable<Float> cir) {
        FovMode mode = OpenBoatUtils.instance.getFovMode();
        float modifier = OpenBoatUtils.instance.getFovModifier();

        if (mode == FovMode.ADDITIVE && modifier == 0) return;

        float normalFov = cir.getReturnValue();

        float fov = switch (mode) {
            case ADDITIVE -> normalFov + modifier;
            case MULTIPLICATIVE -> normalFov * modifier;
            case SET -> modifier;
        };

        if (fov == 0) return;

        cir.setReturnValue(fov);
    }
}
//? }
