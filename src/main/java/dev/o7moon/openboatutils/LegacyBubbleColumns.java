package dev.o7moon.openboatutils;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.Set;

// LegacyBubbleColumns: one pass of 1.21.4's Entity.checkInsideBlocks (oldPosition to position), bubble columns only.
// Every column block the move visits pushes the boat unless the block above is air. 1.21.5 visits other blocks and
// treats any block without collision or fluid above (structure_void) as the top, so it is ported here.
public final class LegacyBubbleColumns {
    public static void apply(Entity boat) {
        for (BlockPos pos : boxTraverseBlocks(boat.oldPosition(), boat.position(), boat.getBoundingBox().deflate(1.0E-5F))) push(boat, pos);
    }

    static boolean push(Entity boat, BlockPos pos) {
        BlockState state = boat.level().getBlockState(pos);
        if (!(state.getBlock() instanceof BubbleColumnBlock) || boat.level().getBlockState(pos.above()).isAir()) return false;
        Vec3 v = boat.getDeltaMovement();
        boat.setDeltaMovement(v.x, state.getValue(BubbleColumnBlock.DRAG_DOWN) ? Math.max(-0.3, v.y - 0.03) : Math.min(0.7, v.y + 0.06), v.z);
        boat.resetFallDistance();
        return true;
    }

    // 1.21.4 only launched boats off columns under air, newer versions also off those under a block like structure_void
    public static boolean isUnderCap(Entity boat) {
        boolean capped = false;
        for (BlockPos pos : BlockPos.betweenClosed(boat.getBoundingBox())) {
            if (!(boat.level().getBlockState(pos).getBlock() instanceof BubbleColumnBlock)) continue;
            BlockState above = boat.level().getBlockState(pos.above());
            if (above.isAir()) return false;
            if (above.getFluidState().isEmpty()) capped = true;
        }
        return capped;
    }

    // 1.21.4 BlockGetter.boxTraverseBlocks and addCollisionsAlongTravel
    static Iterable<BlockPos> boxTraverseBlocks(Vec3 from, Vec3 to, AABB box) {
        Vec3 travel = to.subtract(from);
        if (travel.lengthSqr() < Mth.square(0.99999F)) return BlockPos.betweenClosed(box);

        Set<BlockPos> set = new ObjectLinkedOpenHashSet<>();
        Vec3 end = box.getMinPosition(), start = end.subtract(travel);
        int x = Mth.floor(start.x), y = Mth.floor(start.y), z = Mth.floor(start.z);
        int sx = Mth.sign(travel.x), sy = Mth.sign(travel.y), sz = Mth.sign(travel.z);
        double dx = sx == 0 ? Double.MAX_VALUE : sx / travel.x;
        double dy = sy == 0 ? Double.MAX_VALUE : sy / travel.y;
        double dz = sz == 0 ? Double.MAX_VALUE : sz / travel.z;
        double tx = dx * (sx > 0 ? 1.0 - Mth.frac(start.x) : Mth.frac(start.x));
        double ty = dy * (sy > 0 ? 1.0 - Mth.frac(start.y) : Mth.frac(start.y));
        double tz = dz * (sz > 0 ? 1.0 - Mth.frac(start.z) : Mth.frac(start.z));
        double m = 1.0E-5F;

        for (int steps = 0; tx <= 1.0 || ty <= 1.0 || tz <= 1.0; ) {
            if (tx < ty && tx < tz) { x += sx; tx += dx; }
            else if (tx >= ty && ty < tz) { y += sy; ty += dy; }
            else { z += sz; tz += dz; }
            if (steps++ > 16) break;

            Optional<Vec3> hit = AABB.clip(x, y, z, x + 1, y + 1, z + 1, start, end);
            if (hit.isEmpty()) continue;
            Vec3 p = hit.get();
            // 1.21.4's Mth.clamp: v < min ? min : Math.min(v, max)
            int maxX = Mth.floor((p.x < x + m ? x + m : Math.min(p.x, x + 1.0 - m)) + box.getXsize());
            int maxY = Mth.floor((p.y < y + m ? y + m : Math.min(p.y, y + 1.0 - m)) + box.getYsize());
            int maxZ = Mth.floor((p.z < z + m ? z + m : Math.min(p.z, z + 1.0 - m)) + box.getZsize());
            for (int i = x; i <= maxX; i++) for (int j = y; j <= maxY; j++) for (int k = z; k <= maxZ; k++) set.add(new BlockPos(i, j, k));
        }

        for (BlockPos pos : BlockPos.betweenClosed(box)) set.add(pos.immutable());
        return set;
    }
}
