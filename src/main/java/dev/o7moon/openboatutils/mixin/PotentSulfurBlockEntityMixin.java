package dev.o7moon.openboatutils.mixin;

//? >= 26.2 {
/*import dev.o7moon.openboatutils.ISettingContext;
import dev.o7moon.openboatutils.OpenBoatUtils;
import net.minecraft.world.level.block.entity.PotentSulfurBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(PotentSulfurBlockEntity.class)
public class PotentSulfurBlockEntityMixin {

    // hopefully this never silently changes :pray:
    @ModifyConstant(
            method = "lambda$static$5",
            constant = @Constant(doubleValue = 0.30000001192092896)
    )
    private static double modifyBaseLaunchSpeed(double constant) {
        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            return context.getPotentSulfurBaseLaunchSpeed();
        }

        return constant;
    }

    @ModifyConstant(
            method = "lambda$static$5",
            constant = @Constant(doubleValue = 0.20000000298023224)
    )
    private static double modifyLaunchForce(double constant) {
        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            return context.getPotentSulfurLaunchForce();
        }

        return constant;
    }
}
*///? }