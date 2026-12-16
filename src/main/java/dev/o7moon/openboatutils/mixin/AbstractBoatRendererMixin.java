package dev.o7moon.openboatutils.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.o7moon.openboatutils.ISettingContext;
import dev.o7moon.openboatutils.OpenBoatUtils;
import dev.o7moon.openboatutils.ScaledBoatRenderState;
import dev.o7moon.openboatutils.BoatTranslucentAccess;
//? = 1.21.9 {
/*import net.minecraft.client.renderer.RenderType;
 *///? }
//? >= 1.21.9 {
/*import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
//? >= 26.1 {
/^import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
^///? } else {
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
//? }
*///? } else {
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
//? }
//? < 26.2 {
import net.minecraft.client.model.EntityModel;
//? }
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
//? >= 1.21.11 {
/*import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.client.renderer.rendertype.RenderType;
*///? } else {
import net.minecraft.world.entity.vehicle.AbstractBoat;
//? }
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoatRenderer.class)

public abstract class AbstractBoatRendererMixin {

    @Shadow
    protected abstract EntityModel<BoatRenderState> model();

    @Unique private float openBoatUtils$getScale(AbstractBoat boat) {
        @Nullable ISettingContext boatContext = OpenBoatUtils.instance.getEntityContext(boat.getUUID());

        if (boatContext != null) {
            return boatContext.getScale();
        }

        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            return context.getScale();
        }

        return 1f;
    }

    //? >= 26.3 {
    /*@Redirect(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/resources/ResourceLocation;III)V"
            )
    )
    @SuppressWarnings("unchecked")
    private void openboatutils$translucentSubmit(SubmitNodeCollector collector, Model<Object> model, Object state, PoseStack poseStack, ResourceLocation texture, int light, int overlay, int outlineColor) {
        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            float transparency = Math.clamp(context.getTransparency(), 0.0F, 1.0F);

            if (transparency >= 1.0F) {
                return;
            }

            if (transparency > 0.0F) {
                int a = Math.round((1.0F - transparency) * 255.0F);
                int tint = (a << 24) | 0x00FFFFFF;

                collector.submitModel(
                        model, state, poseStack,
                        RenderTypes.entityTranslucent(texture),
                        light, overlay, tint,
                        null,
                        outlineColor  // no crumbling overlay on the boat path
                );
                return;
            }
        }

        collector.submitModel(model, state, poseStack, texture, light, overlay, outlineColor);
    }
    *///? } else if >= 26.1 {
    /*@Redirect(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/resources/ResourceLocation;IIILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"
            )
    )
    @SuppressWarnings("unchecked")
    private void openboatutils$translucentSubmit(SubmitNodeCollector collector, Model<Object> model, Object state, PoseStack poseStack, ResourceLocation texture, int light, int overlay, int outlineColor, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            float transparency = Math.clamp(context.getTransparency(), 0.0F, 1.0F);

            if (transparency >= 1.0F) {
                return;
            }

            if (transparency > 0.0F) {
                int a = Math.round((1.0F - transparency) * 255.0F);
                int tint = (a << 24) | 0x00FFFFFF;

                collector.submitModel(
                        model, state, poseStack,
                        RenderTypes.entityTranslucent(texture),
                        light, overlay, tint,
                        null,
                        outlineColor, crumbling
                );
                return;
            }
        }

        collector.submitModel(model, state, poseStack, texture, light, overlay, outlineColor, crumbling);
    }
    *///? } else >= 1.21.11 {
    /*@Redirect(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"
            )
    )
    @SuppressWarnings("unchecked")
    private void openboatutils$translucentSubmit(SubmitNodeCollector collector, Model<Object> model, Object state, PoseStack poseStack, RenderType renderType, int light, int overlay, int outlineColor, ModelFeatureRenderer.CrumblingOverlay crumbling) {

        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            float transparency = Math.clamp(context.getTransparency(), 0.0F, 1.0F);

            if (transparency >= 1.0F) {
                return;
            }

            if (transparency > 0.0F && (Object) this instanceof BoatTranslucentAccess access) {
                RenderType translucent = access.openboatutils$getTranslucentRenderType();
                if (translucent != null) {
                    int a = Math.round((1.0F - transparency) * 255.0F);
                    int tint = (a << 24) | 0x00FFFFFF;

                    // 10-arg overload: (model, state, pose, renderType, light, overlay, tintedColor, sprite, outlineColor, crumbling)
                    collector.submitModel(
                            model, state, poseStack,
                            translucent,
                            light, overlay, tint,
                            null,
                            outlineColor, crumbling
                    );
                    return;
                }
            }
        }

        collector.submitModel(model, state, poseStack, renderType, light, overlay, outlineColor, crumbling);
    }
    *///? } else if >= 1.21.9 {
    /*@Redirect(
            method = "submit*",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/RenderType;IIILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"
            )
    )
    @SuppressWarnings("unchecked")
    private void openboatutils$translucentSubmit(SubmitNodeCollector collector, Model<Object> model, Object state, PoseStack poseStack, RenderType renderType, int light, int overlay, int outlineColor, ModelFeatureRenderer.CrumblingOverlay crumbling) {

        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            float transparency = Math.clamp(context.getTransparency(), 0.0F, 1.0F);

            if (transparency >= 1.0F) {
                return;
            }

            if (transparency > 0.0F && (Object) this instanceof BoatRendererTextureAccessor accessor) {
                int a = Math.round((1.0F - transparency) * 255.0F);
                int tint = (a << 24) | 0x00FFFFFF;

                // the original RenderType is cutout (no blending), so swap in a translucent one
                collector.submitModel(
                        model, state, poseStack,
                        RenderType.entityTranslucent(accessor.openboatutils$getTexture()),
                        light, overlay, tint,
                        null,
                        outlineColor, crumbling
                );
                return;
            }
        }

        collector.submitModel(model, state, poseStack, renderType, light, overlay, outlineColor, crumbling);
    }
    *///? } else {
    // The boat's normal RenderType is cutout (no blending), so vertex alpha is ignored
    // (only fully opaque / discarded). Swap in a translucent RenderType for 0 < t < 1.
    @Redirect(
            method = "render(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"
            )
    )
    private VertexConsumer openboatutils$translucentBuffer(MultiBufferSource source, RenderType renderType) {
        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            float transparency = Math.clamp(context.getTransparency(), 0.0F, 1.0F);

            if (transparency > 0.0F && transparency < 1.0F && (Object) this instanceof BoatTranslucentAccess access) {
                RenderType translucent = access.openboatutils$getTranslucentRenderType();
                if (translucent != null) {
                    return source.getBuffer(translucent);
                }
            }
        }

        return source.getBuffer(renderType);
    }

    @Redirect(
            method = "render(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"
            )
    )
    private void openboatutils$tintedRender(EntityModel<BoatRenderState> instance, PoseStack pose, VertexConsumer consumer, int light, int overlay) {

        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();

        if (context != null) {
            float transparency = Math.clamp(context.getTransparency(), 0.0F, 1.0F);

            if (transparency >= 1.0F) return;

            if (transparency > 0.0F) {
                int a = Math.round((1.0F - transparency) * 255.0F);
                instance.renderToBuffer(pose, consumer, light, overlay, (a << 24) | 0x00FFFFFF);
                return;
            }
        }

        instance.renderToBuffer(pose, consumer, light, overlay);
    }
    //? }

    //? >= 1.21.9 {
    /*//? >= 26.1 {
    /^@Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("HEAD"))
    ^///? } else {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At("HEAD"))
    //? }
    private void preRender(BoatRenderState state, PoseStack matrices, SubmitNodeCollector renderCommandQueue, CameraRenderState cameraRenderState, CallbackInfo ci) {
        float scale = ((ScaledBoatRenderState) state).openBoatUtils$getScale();
        matrices.pushPose();

        if (scale < 0) {
            matrices.translate(0, 0.5625 * -scale, 0);
        }

        matrices.scale(scale, scale, scale);

        if (scale < 0) {
            matrices.translate(0, 0.5625 * scale, 0);
        }
    }

    //? >= 26.1 {
    /^@Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("RETURN"))
    ^///? } else {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At("RETURN"))
    //? }
    private void postRender(BoatRenderState state, PoseStack matrices, SubmitNodeCollector renderCommandQueue, CameraRenderState cameraRenderState, CallbackInfo ci) {
        matrices.popPose();
    }
    *///? } else {
    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void preRender(BoatRenderState state, PoseStack matrices, MultiBufferSource vertexConsumerProvider, int i, CallbackInfo ci) {
        float scale = ((ScaledBoatRenderState) state).openBoatUtils$getScale();
        matrices.pushPose();

        if (scale < 0) {
            matrices.translate(0, 0.5625 * -scale, 0);
        }

        matrices.scale(scale, scale, scale);
    }

    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void postRender(BoatRenderState state, PoseStack matrices, MultiBufferSource vertexConsumerProvider, int i, CallbackInfo ci) {
        matrices.popPose();
    }
    //? } else {
    /*@Inject(method = "render(Lnet/minecraft/entity/vehicle/BoatEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("HEAD"))
    private void preRender(BoatEntity boatEntity, float f, float g, MatrixStack matrices, VertexConsumerProvider vertexConsumerProvider, int i, CallbackInfo ci) {
        float scale = openBoatUtils$getScale(boatEntity);
        matrices.push();

        if (scale < 0) {
            matrices.translate(0, 0.5625 * -scale, 0);
        }

        matrices.scale(scale, scale, scale);
    }

    @Inject(method = "render(Lnet/minecraft/entity/vehicle/BoatEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("RETURN"))
    private void postRender(BoatEntity boatEntity, float f, float g, MatrixStack matrices, VertexConsumerProvider vertexConsumerProvider, int i, CallbackInfo ci) {
        matrices.pop();
    }
    *///? }

    //? >= 1.21.11 {
    /*@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V", at = @At("RETURN"))
     *///? } else {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V", at = @At("RETURN"))
    //? }
    private void populateScale(AbstractBoat entity, BoatRenderState state, float tickDelta, CallbackInfo ci) {
        ((ScaledBoatRenderState) state).openBoatUtils$setScale(
                openBoatUtils$getScale(entity)
        );
    }
}