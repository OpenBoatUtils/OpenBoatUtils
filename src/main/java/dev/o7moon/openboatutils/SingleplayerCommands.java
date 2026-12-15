package dev.o7moon.openboatutils;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.o7moon.openboatutils.network.FriendlyByteBufWriter;
import io.github.openboatutils.protocol.OBUPacket;
import io.github.openboatutils.protocol.channels.OBUContextPacket;
import io.github.openboatutils.protocol.channels.OBUSettingsPacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.*;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.minecraft.commands.Commands.*;

public interface SingleplayerCommands {

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var setting = getSettingNode();
        var context = getContextNode();

        dispatcher.register(literal("obu")
                .then(setting)
                .then(context));

        dispatcher.register(setting);
        dispatcher.register(context);

        dispatcher.register(literal("reset").executes(ctx -> {
            if (ctx.getSource().getPlayer() instanceof ServerPlayer player) {
                FriendlyByteBufWriter writer = new FriendlyByteBufWriter();

                try {
                    new OBUSettingsPacket.Reset().write(writer);

                    OpenBoatUtils.SETTING_CHANNEL.sendPacketS2C(player, writer.getByteBuf());
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }

            return Command.SINGLE_SUCCESS;
        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> getSettingNode() {
        return getBoatUtilsNode(literal("setting"), (context, packet) -> {
            if (context.getSource().getPlayer() instanceof ServerPlayer player) {
                FriendlyByteBufWriter writer = new FriendlyByteBufWriter();

                try {
                    packet.write(writer);
                    OpenBoatUtils.SETTING_CHANNEL.sendPacketS2C(player, writer.getByteBuf());
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }

            return Command.SINGLE_SUCCESS;
        }, OBUSettingsPacket.class);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> getContextNode() {
        return getBoatUtilsNode(literal("context"), (context, packet) -> {
            if (context.getSource().getPlayer() instanceof ServerPlayer player) {
                FriendlyByteBufWriter writer = new FriendlyByteBufWriter();

                try {
                    packet.write(writer);
                    OpenBoatUtils.CONTEXT_CHANNEL.sendPacketS2C(player, writer.getByteBuf());
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }

            return Command.SINGLE_SUCCESS;
        }, OBUContextPacket.class);
    }

    @FunctionalInterface
    interface PacketConsumer {
        int consume(CommandContext<CommandSourceStack> context, OBUSettingsPacket packet) throws CommandSyntaxException;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> getBoatUtilsNode(LiteralArgumentBuilder<CommandSourceStack> root, PacketConsumer consumer, Class<? extends OBUPacket> packetClass) {
        for (Class<?> subclass : packetClass.getPermittedSubclasses()) {
            LiteralArgumentBuilder<CommandSourceStack> top = literal(subclass.getSimpleName().toLowerCase());

            List<Field> fields = new ArrayList<>();
            for (Field declaredField : subclass.getDeclaredFields()) {
                if (!declaredField.getType().isEnum() && resolveArgumentType(declaredField.getType()) == null)
                    continue;
                declaredField.setAccessible(true);
                fields.add(declaredField);
            }

            attach(top, subclass, fields, 0, new HashMap<>(), consumer);
            root.then(top);
        }
        return root;
    }

    // Recursively builds the command tree. Enum fields branch into one literal per constant
    private static void attach(ArgumentBuilder<CommandSourceStack, ?> parent, Class<?> subclass, List<Field> fields,
                               int index, Map<Field, Object> enumValues, PacketConsumer consumer) {
        if (index == fields.size()) {
            parent.executes(ctx -> consumer.consume(ctx, buildPacket(subclass, ctx, fields, enumValues)));
            return;
        }

        Field field = fields.get(index);
        if (field.getType().isEnum()) {
            for (Object constant : field.getType().getEnumConstants()) {
                LiteralArgumentBuilder<CommandSourceStack> literal = literal(((Enum<?>) constant).name().toLowerCase());
                Map<Field, Object> next = new HashMap<>(enumValues);
                next.put(field, constant);
                attach(literal, subclass, fields, index + 1, next, consumer);
                parent.then(literal);
            }
        } else {
            RequiredArgumentBuilder<CommandSourceStack, ?> arg = argument(field.getName(), resolveArgumentType(field.getType()));
            attach(arg, subclass, fields, index + 1, enumValues, consumer);
            parent.then(arg);
        }
    }

    private static ArgumentType<?> resolveArgumentType(Class<?> type) {
        return switch (type.getSimpleName()) {
            case "boolean", "Boolean" -> bool();
            case "String" -> string();
            case "List" -> greedyString();
            case "byte", "Byte" -> integer(Byte.MIN_VALUE, Byte.MAX_VALUE);
            case "int", "Integer" -> integer();
            case "float", "Float" -> floatArg();
            case "double", "Double" -> doubleArg();
            case "long", "Long" -> longArg();
            case "short", "Short" -> integer(Short.MIN_VALUE, Short.MAX_VALUE);
            case "CompoundPacketPayload", "CompoundPayload" -> null;
            case "UUID" -> UuidArgument.uuid();
            default -> throw new IllegalStateException("Unexpected value: " + type.getSimpleName());
        };
    }

    private static Object extractValue(CommandContext<CommandSourceStack> ctx, Field field, Map<Field, Object> enumValues) {
        String argName = field.getName();
        Class<?> t = field.getType();

        if (t.isEnum())
            return enumValues.get(field);

        return switch (t.getSimpleName()) {
            case "String" -> getString(ctx, argName);
            case "List" -> Arrays.asList(getString(ctx, argName).split(","));
            case "byte", "Byte" -> (byte) getInteger(ctx, argName);
            case "int", "Integer" -> getInteger(ctx, argName);
            case "float", "Float" -> getFloat(ctx, argName);
            case "double", "Double" -> getDouble(ctx, argName);
            case "long", "Long" -> getLong(ctx, argName);
            case "boolean", "Boolean" -> getBool(ctx, argName);
            case "short", "Short" -> (short) getInteger(ctx, argName);
            default -> throw new IllegalStateException("Unexpected value: " + t.getSimpleName());
        };
    }

    private static OBUSettingsPacket buildPacket(Class<?> subclass, CommandContext<CommandSourceStack> ctx,
                                                 List<Field> fields, Map<Field, Object> enumValues) {
        try {
            Object instance = subclass.getDeclaredConstructor().newInstance();
            for (Field field : fields) {
                field.set(instance, extractValue(ctx, field, enumValues));
            }
            return (OBUSettingsPacket) instance;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Failed to build packet for " + subclass.getSimpleName(), e);
        }
    }

    //? >= 26.4 {
    /*private static ArgumentType<?> string() { return StringArgument.string(); }
    private static ArgumentType<?> greedyString() { return StringArgument.greedyString(); }
    private static ArgumentType<?> bool() { return BooleanArgument.bool(); }
    private static ArgumentType<?> integer() { return IntegerArgument.integer(); }
    private static ArgumentType<?> integer(int min, int max) { return IntegerArgument.integer(min, max); }
    private static ArgumentType<?> floatArg() { return FloatArgument.floatArg(); }
    private static ArgumentType<?> doubleArg() { return DoubleArgument.doubleArg(); }
    private static ArgumentType<?> longArg() { return LongArgument.longArg(); }

    private static String getString(CommandContext<CommandSourceStack> c, String n) { return StringArgument.getString(c, n); }
    private static int getInteger(CommandContext<CommandSourceStack> c, String n) { return IntegerArgument.getInteger(c, n); }
    private static float getFloat(CommandContext<CommandSourceStack> c, String n) { return FloatArgument.getFloat(c, n); }
    private static double getDouble(CommandContext<CommandSourceStack> c, String n) { return DoubleArgument.getDouble(c, n); }
    private static long getLong(CommandContext<CommandSourceStack> c, String n) { return LongArgument.getLong(c, n); }
    private static boolean getBool(CommandContext<CommandSourceStack> c, String n) { return BooleanArgument.getBool(c, n); }
    *///? } else {
    private static ArgumentType<?> string() { return StringArgumentType.string(); }
    private static ArgumentType<?> greedyString() { return StringArgumentType.greedyString(); }
    private static ArgumentType<?> bool() { return BoolArgumentType.bool(); }
    private static ArgumentType<?> integer() { return IntegerArgumentType.integer(); }
    private static ArgumentType<?> integer(int min, int max) { return IntegerArgumentType.integer(min, max); }
    private static ArgumentType<?> floatArg() { return FloatArgumentType.floatArg(); }
    private static ArgumentType<?> doubleArg() { return DoubleArgumentType.doubleArg(); }
    private static ArgumentType<?> longArg() { return LongArgumentType.longArg(); }

    private static String getString(CommandContext<CommandSourceStack> c, String n) { return StringArgumentType.getString(c, n); }
    private static int getInteger(CommandContext<CommandSourceStack> c, String n) { return IntegerArgumentType.getInteger(c, n); }
    private static float getFloat(CommandContext<CommandSourceStack> c, String n) { return FloatArgumentType.getFloat(c, n); }
    private static double getDouble(CommandContext<CommandSourceStack> c, String n) { return DoubleArgumentType.getDouble(c, n); }
    private static long getLong(CommandContext<CommandSourceStack> c, String n) { return LongArgumentType.getLong(c, n); }
    private static boolean getBool(CommandContext<CommandSourceStack> c, String n) { return BoolArgumentType.getBool(c, n); }
    //? }
}