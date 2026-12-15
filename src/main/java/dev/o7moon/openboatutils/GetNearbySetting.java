package dev.o7moon.openboatutils;

//? >= 1.21.11 {
/*import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
*///? } else {
import net.minecraft.world.entity.vehicle.AbstractBoat;
//? }
import org.spongepowered.asm.mixin.Unique;
import io.github.openboatutils.protocol.channels.OBUSettingsPacket;

public interface GetNearbySetting {
    @Unique
    float openboatutils$getAverageNearbySetting(ISettingContext context, AbstractBoat instance, OBUSettingsPacket.PerBlockSetting setting);
}
