package dev.o7moon.openboatutils;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
//? >= 1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
*///? } else {
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.vehicle.AbstractBoat;
//? }
//? >= 26.3 {
/*import net.minecraft.client.resources.model.geometry.ItemQuads;
*///? }
//? >= 26.1 {
/*import com.mojang.blaze3d.platform.Transparency;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
*///? } else if >= 1.21.9 {
/*import net.minecraft.client.renderer.block.model.BakedQuad;
*///? } else {
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
//? }
import org.jetbrains.annotations.Nullable;

//? >= 1.21.9 {
/*import java.util.Arrays;
import java.util.List;
*///? }
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Draws a boat, and what rides in it, with the transparency that is set for that boat. */
public class BoatTransparency {
    private static final Map<RenderType, ResourceLocation> TEXTURES = new ConcurrentHashMap<>();

    /** The transparency of the boat this entity is or rides, 0 = opaque, 1 = invisible. */
    public static float of(Entity entity) {
        AbstractBoat boat;
        if (entity instanceof AbstractBoat self) {
            boat = self;
        } else if (entity.getVehicle() instanceof AbstractBoat vehicle) {
            boat = vehicle;
        } else {
            return 0f;
        }

        @Nullable ISettingContext context = OpenBoatUtils.instance.getBoatContext(boat.getUUID());
        if (context == null) return 0f;

        return Math.clamp(context.getTransparency(), 0f, 1f);
    }

    public static void rememberTexture(RenderType renderType, ResourceLocation texture) {
        TEXTURES.putIfAbsent(renderType, texture);
    }

    private static RenderType translucentType(RenderType renderType) {
        @Nullable ResourceLocation texture = TEXTURES.get(renderType);
        if (texture == null) return renderType;

        //? >= 1.21.11 {
        /*return RenderTypes.entityTranslucent(texture);
        *///? } else {
        return RenderType.entityTranslucent(texture);
        //? }
    }

    private static int fade(int color, float transparency) {
        return ARGB.color(Math.round(ARGB.alpha(color) * (1f - transparency)), color);
    }

    //? >= 1.21.9 {
    /*// Transparency of what is being submitted right now.
    private static float current = 0f;

    public static void begin(EntityRenderState state) {
        current = ((TransparentRenderState) state).openBoatUtils$getTransparency();
    }

    public static void end() {
        current = 0f;
    }

    public static boolean isTransparent() {
        return current > 0f;
    }

    // Has to be skipped instead of drawn with no alpha, because that still hides what is behind it.
    public static boolean isInvisible() {
        return current == 1f;
    }

    public static boolean isWaterMask(RenderType renderType) {
        //? >= 1.21.11 {
        /^return renderType == RenderTypes.waterMask();
        ^///? } else {
        return renderType == RenderType.waterMask();
        //? }
    }

    public static RenderType translucent(RenderType renderType) {
        return current == 0f ? renderType : translucentType(renderType);
    }

    public static int tint(int color) {
        return current == 0f ? color : fade(color, current);
    }

    // Items only tint the quads that have a tint index, so give the other ones an extra index.
    public static int[] tints(int[] tints) {
        if (current == 0f) return tints;

        int[] faded = Arrays.copyOf(tints, tints.length + 1);
        faded[tints.length] = -1;
        for (int i = 0; i < faded.length; i++) {
            faded[i] = tint(faded[i]);
        }
        return faded;
    }

    public static List<BakedQuad> quads(List<BakedQuad> quads, int untinted) {
        if (current == 0f) return quads;

        return quads.stream().map(quad -> translucent(quad, untinted)).toList();
    }

    //? >= 26.1 {
    /^private static BakedQuad translucent(BakedQuad quad, int untinted) {
        BakedQuad.MaterialInfo material = quad.materialInfo();
        int tintIndex = material.tintIndex() >= 0 && material.tintIndex() < untinted ? material.tintIndex() : untinted;
        return new BakedQuad(
                quad.position0(), quad.position1(), quad.position2(), quad.position3(),
                quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(),
                quad.direction(), translucent(material, tintIndex)
        );
    }
    ^///? } else {
    private static BakedQuad translucent(BakedQuad quad, int untinted) {
        int tintIndex = quad.tintIndex() >= 0 && quad.tintIndex() < untinted ? quad.tintIndex() : untinted;
        return withTintIndex(quad, tintIndex);
    }
    //? }
    *///? } else {
    // Only touches what is drawn with an entity texture, not name tags, glints or leashes.
    public static MultiBufferSource apply(MultiBufferSource source, EntityRenderState state) {
        float transparency = ((TransparentRenderState) state).openBoatUtils$getTransparency();
        if (transparency == 0f) return source;

        return renderType -> renderType.format() == DefaultVertexFormat.NEW_ENTITY
                ? new FadedVertexConsumer(source.getBuffer(translucentType(renderType)), transparency)
                : source.getBuffer(renderType);
    }

    private record FadedVertexConsumer(VertexConsumer delegate, float transparency) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            // with no alpha it would still hide what is behind it, so give it no size either
            if (transparency == 1f) {
                delegate.addVertex(0f, 0f, 0f);
            } else {
                delegate.addVertex(x, y, z);
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            delegate.setColor(fade(ARGB.color(alpha, red, green, blue), transparency));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            delegate.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            delegate.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            delegate.setNormal(x, y, z);
            return this;
        }
    }
    //? }

    //? >= 26.3 {
    /*public static ItemQuads quads(ItemQuads quads, int untinted) {
        return current == 0f ? quads : ItemQuads.split(quads(quads.all(), untinted));
    }

    private static BakedQuad.MaterialInfo translucent(BakedQuad.MaterialInfo material, int tintIndex) {
        return BakedQuad.MaterialInfo.of(new Material.Baked(material.sprite(), true), Transparency.TRANSLUCENT, tintIndex, material.shadeDirectionOverride(), material.lightEmission());
    }
    *///? } else if >= 26.1 {
    /*private static BakedQuad.MaterialInfo translucent(BakedQuad.MaterialInfo material, int tintIndex) {
        return BakedQuad.MaterialInfo.of(new Material.Baked(material.sprite(), true), Transparency.TRANSLUCENT, tintIndex, material.shade(), material.lightEmission());
    }
    *///? } else if >= 1.21.11 {
    /*private static BakedQuad withTintIndex(BakedQuad quad, int tintIndex) {
        return new BakedQuad(
                quad.position0(), quad.position1(), quad.position2(), quad.position3(),
                quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(),
                tintIndex, quad.direction(), quad.sprite(), quad.shade(), quad.lightEmission()
        );
    }
    *///? } else if >= 1.21.9 {
    /*private static BakedQuad withTintIndex(BakedQuad quad, int tintIndex) {
        return new BakedQuad(quad.vertices(), tintIndex, quad.direction(), quad.sprite(), quad.shade(), quad.lightEmission());
    }
    *///? }
}
