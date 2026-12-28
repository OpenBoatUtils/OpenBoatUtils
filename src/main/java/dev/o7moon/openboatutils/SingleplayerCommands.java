package dev.o7moon.openboatutils;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.o7moon.openboatutils.network.FriendlyByteBufWriter;
import io.github.openboatutils.protocol.OBUPacket;
import io.github.openboatutils.protocol.channels.OBUContextPacket;
import io.github.openboatutils.protocol.channels.OBUSettingsPacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.*;
import net.minecraft.server.level.ServerPlayer;
import java.lang.reflect.*;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Locale;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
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
        int consume(CommandContext<CommandSourceStack> context, OBUPacket packet) throws CommandSyntaxException;
    }

    record Param(String name, Class<?> type, Type genericType) {}

    private static LiteralArgumentBuilder<CommandSourceStack> getBoatUtilsNode(LiteralArgumentBuilder<CommandSourceStack> root, PacketConsumer consumer, Class<? extends OBUPacket> packetClass) {
        for (Class<?> subclass : packetClass.getPermittedSubclasses()) {
            boolean unsupported = java.util.Arrays.stream(subclass.getDeclaredFields())
                    .anyMatch(f -> !Modifier.isStatic(f.getModifiers())
                            && !f.getType().isEnum()
                            && resolveArgumentType(f.getType()) == null);
            if (unsupported) continue;

            LiteralArgumentBuilder<CommandSourceStack> top = literal(subclass.getSimpleName().toLowerCase(Locale.ROOT));

            List<Field> fields = new ArrayList<>();
            for (Field field : subclass.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                if (!field.getType().isEnum() && resolveArgumentType(field.getType()) == null) continue;
                field.setAccessible(true);
                fields.add(field);
            }

            Constructor<?> enumConstructor = findEnumConstructor(subclass);
            List<Param> params = new ArrayList<>();

            if (enumConstructor != null) {
                Parameter[] parameters = enumConstructor.getParameters();
                for (int i = 0; i < parameters.length; i++) {
                    Parameter p = parameters[i];
                    // Real parameter names only exist when compiled with -parameters
                    String name = p.isNamePresent() ? p.getName()
                            : fields.size() == parameters.length ? fields.get(i).getName()
                            : "arg" + i;
                    params.add(new Param(name, p.getType(), p.getParameterizedType()));
                }
            } else {
                for (Field field : fields) {
                    params.add(new Param(field.getName(), field.getType(), field.getGenericType()));
                }
            }

            // Lists and sets go last so they can be greedy strings
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < params.size(); i++) order.add(i);
            order.sort(Comparator.comparing(i -> isCollection(params.get(i).type())));

            attach(top, params, order, 0, new HashMap<>(), (ctx, values) ->
                    consumer.consume(ctx, buildPacket(subclass, enumConstructor, fields, params, ctx, values)));
            root.then(top);
        }
        return root;
    }

    @FunctionalInterface
    interface Executor {
        int run(CommandContext<CommandSourceStack> ctx, Map<Integer, Object> enumValues) throws CommandSyntaxException;
    }

    private static Constructor<?> findEnumConstructor(Class<?> subclass) {
        Constructor<?> best = null;
        int bestScore = 0;

        for (Constructor<?> constructor : subclass.getConstructors()) {
            int score = 0;
            boolean supported = true;

            for (Parameter p : constructor.getParameters()) {
                if (p.getType() == EnumSet.class) score += 100;
                else if (p.getType().isEnum()) score += 1;
                else if (p.getType() != List.class && !isScalar(p.getType())) supported = false;
            }

            if (supported && score > bestScore) {
                best = constructor;
                bestScore = score;
            }
        }
        return best;
    }

    private static boolean isScalar(Class<?> type) {
        return switch (type.getSimpleName()) {
            case "boolean", "Boolean", "String", "byte", "Byte", "short", "Short", "int", "Integer",
                 "long", "Long", "float", "Float", "double", "Double", "UUID" -> true;
            default -> false;
        };
    }

    private static boolean isCollection(Class<?> type) {
        return type == List.class || type == EnumSet.class;
    }

    private static Class<?> elementType(Type genericType) {
        return (Class<?>) ((ParameterizedType) genericType).getActualTypeArguments()[0];
    }

    // Recursively builds the command tree. Enum params branch into one literal per constant
    private static void attach(ArgumentBuilder<CommandSourceStack, ?> parent, List<Param> params, List<Integer> order,
                               int depth, Map<Integer, Object> enumValues, Executor executor) {
        if (depth == order.size()) {
            parent.executes(ctx -> executor.run(ctx, enumValues));
            return;
        }

        int index = order.get(depth);
        Param param = params.get(index);
        Class<?> type = param.type();

        if (type.isEnum()) {
            for (Object constant : type.getEnumConstants()) {
                LiteralArgumentBuilder<CommandSourceStack> node = literal(((Enum<?>) constant).name().toLowerCase(Locale.ROOT));
                Map<Integer, Object> next = new HashMap<>(enumValues);
                next.put(index, constant);
                attach(node, params, order, depth + 1, next, executor);
                parent.then(node);
            }
            return;
        }

        // A greedy string is only valid as the final argument
        ArgumentType<?> argumentType = isCollection(type)
                ? (depth == order.size() - 1 ? greedyString() : string())
                : resolveArgumentType(type);
        RequiredArgumentBuilder<CommandSourceStack, ?> arg = argument(param.name(), argumentType);

        attach(arg, params, order, depth + 1, enumValues, executor);
        parent.then(arg);
    }

    private static ArgumentType<?> resolveArgumentType(Class<?> type) {
        return switch (type.getSimpleName()) {
            case "boolean", "Boolean" -> bool();
            case "String" -> string();
            case "List", "EnumSet" -> greedyString();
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

    private static Object extractValue(CommandContext<CommandSourceStack> ctx, Param param) throws CommandSyntaxException {
        String name = param.name();
        Class<?> type = param.type();

        if (type == EnumSet.class || type == List.class) {
            Class<?> element = elementType(param.genericType());
            List<Object> values = new ArrayList<>();
            for (String raw : getString(ctx, name).split(",")) {
                values.add(parseElement(element, raw.trim()));
            }
            if (type == List.class) return values;

            @SuppressWarnings({"unchecked", "rawtypes"})
            EnumSet set = EnumSet.noneOf((Class) element);
            set.addAll(values);
            return set;
        }

        return switch (type.getSimpleName()) {
            case "String" -> getString(ctx, name);
            case "byte", "Byte" -> (byte) getInteger(ctx, name);
            case "short", "Short" -> (short) getInteger(ctx, name);
            case "int", "Integer" -> getInteger(ctx, name);
            case "long", "Long" -> getLong(ctx, name);
            case "float", "Float" -> getFloat(ctx, name);
            case "double", "Double" -> getDouble(ctx, name);
            case "boolean", "Boolean" -> getBool(ctx, name);
            case "UUID" -> UuidArgument.getUuid(ctx, name);
            default -> throw new IllegalStateException("Unexpected value: " + type.getSimpleName());
        };
    }

    private static Object parseElement(Class<?> type, String raw) throws CommandSyntaxException {
        try {
            if (type.isEnum()) {
                for (Object constant : type.getEnumConstants()) {
                    if (((Enum<?>) constant).name().equalsIgnoreCase(raw)) return constant;
                }
            } else if (type == String.class) {
                return raw;
            } else if (type == Short.class) {
                return Short.parseShort(raw);
            } else if (type == Byte.class) {
                return Byte.parseByte(raw);
            } else if (type == Integer.class) {
                return Integer.parseInt(raw);
            }
        } catch (NumberFormatException ignored) {
            // reported below
        }
        throw new SimpleCommandExceptionType(new LiteralMessage("Invalid value: " + raw)).create();
    }

    private static OBUPacket buildPacket(Class<?> subclass, Constructor<?> enumConstructor, List<Field> fields, List<Param> params, CommandContext<CommandSourceStack> ctx, Map<Integer, Object> enumValues) throws CommandSyntaxException {
        Object[] values = new Object[params.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = params.get(i).type().isEnum() ? enumValues.get(i) : extractValue(ctx, params.get(i));
        }

        try {
            if (enumConstructor != null) {
                return (OBUPacket) enumConstructor.newInstance(values);
            }

            Object instance = subclass.getDeclaredConstructor().newInstance();
            for (int i = 0; i < values.length; i++) {
                fields.get(i).set(instance, values[i]);
            }
            return (OBUPacket) instance;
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