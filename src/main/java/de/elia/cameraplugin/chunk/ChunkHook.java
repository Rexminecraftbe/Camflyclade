package de.elia.cameraplugin.chunk;

import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The internals of the server that a frozen camera needs, see
 * {@link CamChunkFreeze}: a filter in the connection of the camera player,
 * which looks at every packet before it goes out and holds back the ones
 * about chunks that {@link FrozenView} says no to.
 *
 * <p>The filter is a handler of Netty, the network library under the
 * server, slipped into the line of the player's connection. The plugin does
 * not build against Netty: the handler is a {@link Proxy} of its interface,
 * looked up from the server like everything else here.</p>
 *
 * <p>Internals are no API, and they do change: in 26.3 the packet of a chunk
 * became a record, its {@code getX()} became {@code x()}, and the game itself
 * keeps fields private that Paper makes public. So nothing here hangs on one
 * spelling. A number is read through the method of a record, the getter of a
 * class, or the field itself, whichever is there; a field is found by its type
 * when its name is gone. What still cannot be found makes {@link #load} fail,
 * and with it only the frozen camera: the rest of the plugin never comes
 * here. A packet the filter cannot read goes out untouched, and the plugin
 * hears about it, see {@link #takeError()}.</p>
 *
 * <p>Built once by {@link #load}, and never changed after: the connections
 * read it from their own threads.</p>
 */
final class ChunkHook {

    /** The name of the filter in the line of a connection. */
    static final String HANDLER = "camfly_chunk_freeze";

    /** The handler of the game in that line; the filter goes in right before it. */
    private static final String GAME_HANDLER = "packet_handler";

    private static final String GAME = "net.minecraft.network.protocol.game.";
    private static final String CHUNK = GAME + "ClientboundLevelChunkWithLightPacket";
    private static final String FORGET = GAME + "ClientboundForgetLevelChunkPacket";
    private static final String CENTER = GAME + "ClientboundSetChunkCacheCenterPacket";
    private static final String LIGHT = GAME + "ClientboundLightUpdatePacket";
    private static final String RESPAWN = GAME + "ClientboundRespawnPacket";
    private static final String LOGIN = GAME + "ClientboundLoginPacket";
    private static final String CHUNK_POS = "net.minecraft.world.level.ChunkPos";
    private static final String CONNECTION = "net.minecraft.network.Connection";
    private static final String GAME_LISTENER = "net.minecraft.server.network.ServerGamePacketListenerImpl";

    private static final String CHANNEL = "io.netty.channel.Channel";
    private static final String PIPELINE = "io.netty.channel.ChannelPipeline";
    private static final String NETTY_HANDLER = "io.netty.channel.ChannelHandler";
    private static final String OUTBOUND = "io.netty.channel.ChannelOutboundHandler";
    private static final String CONTEXT = "io.netty.channel.ChannelHandlerContext";
    private static final String PROMISE = "io.netty.channel.ChannelPromise";

    /** Reads a whole number out of an object of the game. */
    @FunctionalInterface
    private interface IntRead {
        int read(Object from) throws ReflectiveOperationException;
    }

    /** Reads an object out of an object of the game. */
    @FunctionalInterface
    private interface Read {
        Object read(Object from) throws ReflectiveOperationException;
    }

    /** A packet the filter knows: what it says, and where its chunk is, if it names one. */
    private record Known(FrozenView.Kind kind, IntRead x, IntRead z) {
    }

    /** One connection with the filter in it. */
    record Hooked(Object channel, Object connection, Object listener, Object handler) {
    }

    /** The packets about chunks, by their class. */
    private final Map<Class<?>, Known> known;
    private final Constructor<?> centerPacket;
    /** Throws one chunk out of a client, or {@code null} where it cannot be built: then nothing is thrown out. */
    private final Constructor<?> forgetPacket;
    private final Constructor<?> chunkPos;

    private final Class<?> gameListener;
    private final Class<?> connectionType;
    private final Class<?> channelType;
    /** What the network connection answers to right now, or {@code null} where it cannot be asked. */
    private final Method packetListener;

    private final Class<?> outbound;
    private final Method pipeline;
    private final Method names;
    private final Method addBefore;
    private final Method addLast;
    private final Method remove;
    private final Method removeByName;
    private final Method writeAndFlush;
    private final Method contextWrite;
    private final Method fireExceptionCaught;
    private final Method trySuccess;
    /** What the filter hands on as it is, by name: every other way out of the line. */
    private final Map<String, Method> forwards;

    /** {@code getHandle()} of the server's player, by the class of the Bukkit player. */
    private final Map<Class<?>, Method> handles = new ConcurrentHashMap<>();
    /** The fields that lead from the server's player to its channel, by class and type. */
    private final Map<String, Field> fields = new ConcurrentHashMap<>();
    /** The first packet the filter could not read, for the main thread to report. */
    private final AtomicReference<Throwable> error = new AtomicReference<>();

    private ChunkHook(ClassLoader server) throws ReflectiveOperationException {
        Map<Class<?>, Known> packets = new HashMap<>();
        Class<?> chunk = Class.forName(CHUNK, false, server);
        packets.put(chunk, new Known(FrozenView.Kind.CHUNK, intOf(chunk, "x"), intOf(chunk, "z")));
        Class<?> center = Class.forName(CENTER, false, server);
        packets.put(center, new Known(FrozenView.Kind.CENTER, intOf(center, "x"), intOf(center, "z")));
        Class<?> posType = Class.forName(CHUNK_POS, false, server);
        IntRead posX = intOf(posType, "x");
        IntRead posZ = intOf(posType, "z");
        Class<?> forget = Class.forName(FORGET, false, server);
        Read pos = objectOf(forget, "pos", posType);
        packets.put(forget, new Known(FrozenView.Kind.FORGET,
                from -> posX.read(pos.read(from)), from -> posZ.read(pos.read(from))));
        packets.put(Class.forName(RESPAWN, false, server), new Known(FrozenView.Kind.RESET, null, null));
        // Not needed to freeze: without them light comes through as it is,
        // and the game starting over in the middle of a flight - which only
        // a change of its settings does - is not seen.
        try {
            Class<?> light = Class.forName(LIGHT, false, server);
            packets.put(light, new Known(FrozenView.Kind.LIGHT, intOf(light, "x"), intOf(light, "z")));
        } catch (ReflectiveOperationException ex) {
            // Light as it comes.
        }
        try {
            packets.put(Class.forName(LOGIN, false, server), new Known(FrozenView.Kind.RESET, null, null));
        } catch (ClassNotFoundException ex) {
            // Not seen.
        }
        known = Map.copyOf(packets);
        centerPacket = center.getConstructor(int.class, int.class);
        Constructor<?> forgetOne = null;
        Constructor<?> posOne = null;
        try {
            posOne = posType.getConstructor(int.class, int.class);
            forgetOne = forget.getConstructor(posType);
        } catch (NoSuchMethodException ex) {
            // Nothing is thrown out at the end; what the client kept beyond
            // the server's view goes once the camera moves on.
        }
        forgetPacket = forgetOne;
        chunkPos = posOne;

        gameListener = Class.forName(GAME_LISTENER, false, server);
        connectionType = Class.forName(CONNECTION, false, server);
        Method asked = null;
        try {
            asked = connectionType.getMethod("getPacketListener");
        } catch (NoSuchMethodException ex) {
            // Taken to be the game.
        }
        packetListener = asked;

        // Netty comes with the server: whatever loaded the connection knows it.
        ClassLoader netty = connectionType.getClassLoader();
        channelType = Class.forName(CHANNEL, false, netty);
        Class<?> pipelineType = Class.forName(PIPELINE, false, netty);
        Class<?> handlerType = Class.forName(NETTY_HANDLER, false, netty);
        outbound = Class.forName(OUTBOUND, false, netty);
        Class<?> context = Class.forName(CONTEXT, false, netty);
        Class<?> promise = Class.forName(PROMISE, false, netty);
        pipeline = channelType.getMethod("pipeline");
        names = pipelineType.getMethod("names");
        addBefore = pipelineType.getMethod("addBefore", String.class, String.class, handlerType);
        addLast = pipelineType.getMethod("addLast", String.class, handlerType);
        remove = pipelineType.getMethod("remove", handlerType);
        removeByName = pipelineType.getMethod("remove", String.class);
        writeAndFlush = channelType.getMethod("writeAndFlush", Object.class);
        contextWrite = context.getMethod("write", Object.class, promise);
        fireExceptionCaught = context.getMethod("fireExceptionCaught", Throwable.class);
        trySuccess = promise.getMethod("trySuccess");
        // Every other way out of the line goes on to the next handler as it
        // came: bind(ctx, address, promise) is ctx.bind(address, promise).
        Map<String, Method> onward = new HashMap<>();
        for (Method method : outbound.getMethods()) {
            String name = method.getName();
            if (name.equals("write") || name.equals("handlerAdded") || name.equals("handlerRemoved")
                    || name.equals("exceptionCaught") || Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params.length == 0 || params[0] != context) {
                throw new NoSuchMethodException("Netty handler method " + name + " takes no context first");
            }
            Class<?>[] rest = new Class<?>[params.length - 1];
            System.arraycopy(params, 1, rest, 0, rest.length);
            onward.put(name, context.getMethod(name, rest));
        }
        forwards = Map.copyOf(onward);
        // A filter is made once here, so that whatever Netty asks of the
        // class of its handlers fails now and not at the first player.
        newFilter(null);
    }

    /**
     * Looks up everything, at the start and with every reload.
     *
     * @throws ReflectiveOperationException when something is missing; the
     *                                      message says what
     * @throws LinkageError                 when the server does not have it the way it was found
     */
    static ChunkHook load() throws ReflectiveOperationException {
        return new ChunkHook(Player.class.getClassLoader());
    }

    // ------------------------------------------------------------ the filter

    /** The handler that goes into the line: a proxy of Netty's interface, deciding with this view. */
    private Object newFilter(FrozenView view) {
        return Proxy.newProxyInstance(outbound.getClassLoader(), new Class<?>[] {outbound}, new Filter(view));
    }

    /** Decides for each packet going out, on the thread of the connection. */
    private final class Filter implements InvocationHandler {

        private final FrozenView view;

        Filter(FrozenView view) {
            this.view = view;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (method.getDeclaringClass() == Object.class) {
                return switch (name) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> HANDLER;
                };
            }
            switch (name) {
                case "write" -> {
                    if (!passes(args[1])) {
                        // Held back: whoever waits on the packet hears it went out.
                        call(trySuccess, args[2]);
                        return null;
                    }
                    call(contextWrite, args[0], args[1], args[2]);
                    return null;
                }
                case "handlerAdded", "handlerRemoved" -> {
                    return null;
                }
                case "exceptionCaught" -> {
                    call(fireExceptionCaught, args[0], args[1]);
                    return null;
                }
                default -> {
                    Method onward = forwards.get(name);
                    if (onward == null) {
                        return null;
                    }
                    Object[] rest = new Object[args.length - 1];
                    System.arraycopy(args, 1, rest, 0, rest.length);
                    call(onward, args[0], rest);
                    return null;
                }
            }
        }

        /** Whether a packet goes out; one the filter cannot read always does. */
        private boolean passes(Object packet) {
            Known kind = packet == null ? null : known.get(packet.getClass());
            if (kind == null || view == null) {
                return true;
            }
            try {
                int x = kind.x() == null ? 0 : kind.x().read(packet);
                int z = kind.z() == null ? 0 : kind.z().read(packet);
                return view.passes(kind.kind(), x, z);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                error.compareAndSet(null, ex);
                return true;
            }
        }
    }

    /** Calls a method of Netty, with what it throws thrown as it is. */
    private static Object call(Method method, Object target, Object... args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException ex) {
            throw ex.getCause();
        }
    }

    /** The first problem the filter had with a packet since the last call, or {@code null}. */
    Throwable takeError() {
        return error.getAndSet(null);
    }

    // ------------------------------------------------------------ connections

    /**
     * Puts a filter deciding with this view into the connection of the
     * player. A filter of an earlier start still in it is taken out.
     *
     * @throws ReflectiveOperationException when the connection cannot be reached
     */
    Hooked install(Player player, FrozenView view) throws ReflectiveOperationException {
        Method handle = handles.get(player.getClass());
        if (handle == null) {
            handle = player.getClass().getMethod("getHandle");
            handles.put(player.getClass(), handle);
        }
        Object serverPlayer = handle.invoke(player);
        Object listener = field(serverPlayer, gameListener, "connection");
        Object connection = field(listener, connectionType, "connection");
        Object channel = field(connection, channelType, "channel");
        if (listener == null || connection == null || channel == null) {
            throw new NoSuchFieldException("the connection of " + player.getName() + " is not there");
        }
        Object line = call0(pipeline, channel);
        @SuppressWarnings("unchecked")
        List<String> present = (List<String>) call0(names, line);
        Object filter = newFilter(view);
        if (present.contains(HANDLER)) {
            // A filter left behind, by a start of the plugin that was not
            // switched off the way it should have been.
            call0(removeByName, line, HANDLER);
        }
        if (present.contains(GAME_HANDLER)) {
            call0(addBefore, line, GAME_HANDLER, HANDLER, filter);
        } else {
            // The handler of the game goes by another name: every packet of
            // the game comes from the end of the line, where the filter then is.
            call0(addLast, line, HANDLER, filter);
        }
        return new Hooked(channel, connection, listener, filter);
    }

    /** Takes the filter out of the connection again; a connection that is closed already lost it with itself. */
    void uninstall(Hooked hooked) {
        try {
            call0(remove, call0(pipeline, hooked.channel()), hooked.handler());
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // Not in the line any more.
        }
    }

    /**
     * Tells the client where the middle of the chunks it keeps is. It throws
     * away every chunk too far from there, and ignores any that comes from
     * too far.
     */
    void sendCenter(Hooked hooked, int x, int z) {
        try {
            send(hooked, centerPacket.newInstance(x, z));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // The server sends the middle itself with the next chunk the
            // camera flies into.
        }
    }

    /** Whether {@link #forget} can throw a chunk out of a client here. */
    boolean canForget() {
        return forgetPacket != null;
    }

    /** Throws a chunk out of the client. */
    boolean forget(Hooked hooked, int x, int z) {
        if (forgetPacket == null) {
            return false;
        }
        try {
            return send(hooked, forgetPacket.newInstance(chunkPos.newInstance(x, z)));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return false;
        }
    }

    /**
     * Writes a packet into the line from its end, through the filter, while
     * the connection is still at the game: between two - while the game's
     * settings change - the packet would not fit.
     */
    private boolean send(Hooked hooked, Object packet) throws ReflectiveOperationException {
        if (packetListener != null && packetListener.invoke(hooked.connection()) != hooked.listener()) {
            return false;
        }
        call0(writeAndFlush, hooked.channel(), packet);
        return true;
    }

    private static Object call0(Method method, Object target, Object... args) throws ReflectiveOperationException {
        return method.invoke(target, args);
    }

    // ------------------------------------------------------------ reading the game

    /**
     * The value of a field of this type in the object: the one by this name
     * where there is one, otherwise the first of the type, in the class or
     * above it. Private ones too - the game has them private, Paper makes
     * some of them public, and that may change.
     */
    private Object field(Object owner, Class<?> type, String name) throws ReflectiveOperationException {
        if (owner == null) {
            return null;
        }
        String key = owner.getClass().getName() + '>' + type.getName();
        Field found = fields.get(key);
        if (found == null) {
            found = findField(owner.getClass(), type, name);
            fields.put(key, found);
        }
        return found.get(owner);
    }

    private static Field findField(Class<?> in, Class<?> type, String name) throws NoSuchFieldException {
        Field byType = null;
        for (Class<?> c = in; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || !type.isAssignableFrom(field.getType())) {
                    continue;
                }
                if (field.getName().equals(name)) {
                    field.setAccessible(true);
                    return field;
                }
                if (byType == null) {
                    byType = field;
                }
            }
        }
        if (byType == null) {
            throw new NoSuchFieldException("no " + type.getSimpleName() + " in " + in.getName());
        }
        byType.setAccessible(true);
        return byType;
    }

    /**
     * Reads a whole number of the game: through the method of a record
     * ({@code x()}), the getter of a class ({@code getX()}), or the field.
     */
    private static IntRead intOf(Class<?> type, String name) throws NoSuchFieldException {
        for (String method : List.of(name, getter(name))) {
            try {
                Method found = type.getMethod(method);
                if (found.getReturnType() == int.class) {
                    return from -> (int) found.invoke(from);
                }
            } catch (NoSuchMethodException ex) {
                // The next spelling.
            }
        }
        Field field = ownField(type, name, int.class);
        return field::getInt;
    }

    /** Reads an object of this type out of a packet, the same ways as {@link #intOf}; by type when the name is gone. */
    private static Read objectOf(Class<?> type, String name, Class<?> of) throws NoSuchFieldException {
        for (String method : List.of(name, getter(name))) {
            try {
                Method found = type.getMethod(method);
                if (of.isAssignableFrom(found.getReturnType())) {
                    return found::invoke;
                }
            } catch (NoSuchMethodException ex) {
                // The next spelling.
            }
        }
        Field field = findField(type, of, name);
        return field::get;
    }

    private static Field ownField(Class<?> type, String name, Class<?> of) throws NoSuchFieldException {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                if (field.getType() == of) {
                    field.setAccessible(true);
                    return field;
                }
            } catch (NoSuchFieldException ex) {
                // Further up.
            }
        }
        throw new NoSuchFieldException(name + " in " + type.getName());
    }

    private static String getter(String name) {
        return "get" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
