package dev.o7moon.openboatutils;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
//? >= 1.21.5 {
/*import net.minecraft.world.entity.InsideBlockEffectApplier;
*///? }
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.Mth;

// The parts of 1.21.4's boat movement that newer versions do differently, one setting each, called from EntityMixin and BoatMixin
public final class LegacyPhysics {
    // LegacySteering: Mth.sin and Mth.cos worked out the table index with floats, 1.21.11 does it with doubles and 26.4 also rounds it
    public static float sin(float angle) {
        return sinTable((int) (angle * 10430.378F));
    }

    public static float cos(float angle) {
        return sinTable((int) (angle * 10430.378F + 16384.0F));
    }

    private static float sinTable(int index) {
        return (float) Math.sin((index & 65535) * Math.PI * 2.0 / 65536.0);
    }

    // LegacyBlockEffects, Entity.checkInsideBlocks: one straight line from the old position, 1.21.5 walks each axis on its own
    //? >= 1.21.5 {
    /*public static void checkInsideBlocks(Entity boat, InsideBlockEffectApplier applier, boolean columns) {
        Level level = boat.level();
        Vec3 from = boat.oldPosition(), to = boat.position();
        AABB start = boat.getDimensions(boat.getPose()).makeBoundingBox(from);

        for (BlockPos pos : LegacyBubbleColumns.boxTraverseBlocks(from, to, boat.getBoundingBox().deflate(1.0E-5F))) {
            if (columns && LegacyBubbleColumns.push(boat, pos)) continue;

            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getEntityInsideCollisionShape(level, pos, boat);
            if (shape == Shapes.block() || start.collidedAlongVector(to.subtract(from), shape.move(new Vec3(pos)).toAabbs())) {
                //? >= 1.21.11 {
                /^state.entityInside(level, pos, boat, applier, true);
                ^///? } else {
                state.entityInside(level, pos, boat, applier);
                //? }
            }
        }
    }
    *///? }

    // LegacyCurrents, Entity.updateFluidHeightAndDoFluidPushing. 26.1 measures the depth from a lower point and skips weak
    // currents, 26.4 also adds water and lava up and compares other speeds with the minimum
    public static void pushByFluid(Entity boat, TagKey<Fluid> fluid, double scale) {
        if (boat.touchingUnloadedChunk()) return;

        AABB box = boat.getBoundingBox().deflate(0.001);
        double depth = 0.0;
        Vec3 flow = Vec3.ZERO;
        int count = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = Mth.floor(box.minX); x < Mth.ceil(box.maxX); x++) {
            for (int y = Mth.floor(box.minY); y < Mth.ceil(box.maxY); y++) {
                for (int z = Mth.floor(box.minZ); z < Mth.ceil(box.maxZ); z++) {
                    pos.set(x, y, z);
                    FluidState state = boat.level().getFluidState(pos);
                    if (!state.is(fluid)) continue;

                    double surface = y + state.getHeight(boat.level(), pos);
                    if (surface < box.minY) continue;

                    depth = Math.max(surface - box.minY, depth);
                    Vec3 blockFlow = state.getFlow(boat.level(), pos);
                    flow = flow.add(depth < 0.4 ? blockFlow.scale(depth) : blockFlow);
                    count++;
                }
            }
        }

        if (flow.length() <= 0.0) return;

        Vec3 velocity = boat.getDeltaMovement();
        Vec3 push = flow.scale(1.0 / count).normalize().scale(scale);
        if (Math.abs(velocity.x) < 0.003 && Math.abs(velocity.z) < 0.003 && push.length() < 0.0045000000000000005) {
            push = push.normalize().scale(0.0045000000000000005);
        }
        boat.setDeltaMovement(velocity.add(push));
    }
}
