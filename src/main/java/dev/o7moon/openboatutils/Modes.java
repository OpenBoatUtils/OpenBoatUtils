package dev.o7moon.openboatutils;

import io.github.openboatutils.protocol.CollisionMode;
import io.github.openboatutils.protocol.Mode;
import io.github.openboatutils.protocol.PerBlockSetting;
import io.github.openboatutils.protocol.channels.OBUSettingsPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

public interface Modes {
    static void setMode(Mode mode) {
        if (!(OpenBoatUtils.instance.getActiveContext() instanceof MutableContext context)) return;

        switch (mode) {
            case Mode.RALLY -> context
                    .setDefaultSlipperiness(0.98f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setStepSize(1.25f);

            case Mode.RALLY_BLUE -> context
                    .setDefaultSlipperiness(0.989f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setStepSize(1.25f);

            case Mode.BA_NOFD -> context
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.98f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true);

            case Mode.PARKOUR -> context
                    .setDefaultSlipperiness(0.98f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setJumpForce(0.36f)
                    .setStepSize(0.5f);

            case Mode.BA_BLUE_NOFD -> context
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.989f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true);

            case Mode.PARKOUR_BLUE -> context
                    .setDefaultSlipperiness(0.989f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setJumpForce(0.36f)
                    .setStepSize(0.5f);

            case Mode.BA -> context
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.98f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true);

            case Mode.BA_BLUE -> context
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.989f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true);

            case Mode.BROKEN_SLIME_RALLY -> context
                    .setDefaultSlipperiness(0.98f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setStepSize(1.25f)
                    .breakSlimePlease();

            case Mode.BROKEN_SLIME_RALLY_BLUE -> context
                    .setDefaultSlipperiness(0.989f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setStepSize(1.25f)
                    .breakSlimePlease();

            case Mode.BROKEN_SLIME_BA_NOFD -> context
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.98f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true)
                    .breakSlimePlease();

            case Mode.BROKEN_SLIME_PARKOUR -> context
                    .setDefaultSlipperiness(0.98f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setJumpForce(0.36f)
                    .setStepSize(0.5f)
                    .breakSlimePlease();

            case Mode.BROKEN_SLIME_BA_BLUE_NOFD -> context
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.989f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true)
                    .breakSlimePlease();

            case Mode.BROKEN_SLIME_PARKOUR_BLUE -> context
                    .setDefaultSlipperiness(0.989f)
                    .setFallDamage(false)
                    .setAirControl(true)
                    .setJumpForce(0.36f)
                    .setStepSize(0.5f)
                    .breakSlimePlease();

            case Mode.BROKEN_SLIME_BA -> context
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.98f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true)
                    .breakSlimePlease();

            case Mode.BROKEN_SLIME_BA_BLUE -> context
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.989f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true)
                    .breakSlimePlease();

            case Mode.JUMP_BLOCKS -> context
                    .setBlockSetting(ResourceLocation.withDefaultNamespace("orange_concrete"), PerBlockSetting.JUMP_FORCE, 0.36f)
                    .setBlockSetting(ResourceLocation.withDefaultNamespace("black_concrete"), PerBlockSetting.JUMP_FORCE, 0.0f)
                    .setBlockSetting(ResourceLocation.withDefaultNamespace("green_concrete"), PerBlockSetting.JUMP_FORCE, 0.5f)
                    .setBlockSetting(ResourceLocation.withDefaultNamespace("yellow_concrete"), PerBlockSetting.JUMP_FORCE, 0.18f);

            case Mode.BOOSTER_BLOCKS -> context
                    .setBlockSetting(ResourceLocation.withDefaultNamespace("magenta_glazed_terracotta"), PerBlockSetting.FORWARD_ACCEL, 0.08f)
                    .setBlockSetting(ResourceLocation.withDefaultNamespace("light_gray_glazed_terracotta"), PerBlockSetting.YAW_ACCEL, 0.08f);

            case Mode.DEFAULT_ICE -> context.setDefaultSlipperiness(0.98f);

            case Mode.DEFAULT_NINE_EIGHT_FIVE -> context.setDefaultSlipperiness(0.985f);

            case Mode.NOCOL_BOATS_AND_PLAYERS -> context.setCollisionMode(CollisionMode.NO_BOATS_OR_PLAYERS);

            case Mode.NOCOL_ALL_ENTITIES -> context.setCollisionMode(CollisionMode.NO_ENTITIES);

            case Mode.BA_JANKLESS -> context
                    .setStepWhileFalling(true)
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.98f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true);

            case Mode.BA_BLUE_JANKLESS -> context
                    .setStepWhileFalling(true)
                    .setAirControl(true)
                    .setBlockSlipperiness(BuiltInRegistries.BLOCK.getKey(Blocks.AIR), 0.989f)
                    .setStepSize(1.25f)
                    .setWaterElevation(true);

            case DEFAULT_BLUE_ICE -> context.setDefaultSlipperiness(0.989f);

            case LEGACY_1_21_4 -> context
                    .setHasLegacyBubbleColumns(true)
                    .setHasLegacySlimeBounce(true)
                    .setHasLegacySteering(true)
                    .setHasLegacyBedBounce(true)
                    .setHasLegacyCurrents(true)
                    .setHasLegacyBlockEffects(true)
                    .setHasLegacyStepCollisions(true)
                    .setHasLegacyFallDistance(true)
                    .setHasLegacyBubbleLaunch(true);
        }
    }
}
