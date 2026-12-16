package dev.o7moon.openboatutils;

//? >= 1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
 *///? } else {
import net.minecraft.client.renderer.RenderType;
//? }
import org.jetbrains.annotations.Nullable;

public interface BoatTranslucentAccess {
    @Nullable RenderType openboatutils$getTranslucentRenderType();
}