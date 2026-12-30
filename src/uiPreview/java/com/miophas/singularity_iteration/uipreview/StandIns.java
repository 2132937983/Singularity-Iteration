package com.miophas.singularity_iteration.uipreview;

import net.minecraft.client.multiplayer.PlayerInfo;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.main.GameConfig;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import org.jetbrains.annotations.Nullable;

/**
 * What a screen asks of the client, without the client: nothing here opens a window, ticks, connects or loads a world.
 * What a screen would send is written down ({@link Sent}).
 */
final class StandIns {
    private StandIns() {}

    /** What the screens sent since the last {@link #clear}. */
    static final class Sent {
        final List<String> lines = new ArrayList<>();

        void add(String line) { lines.add(line); }
        List<String> clear() {
            List<String> before = List.copyOf(lines);
            lines.clear();
            return before;
        }
    }

    /** The client: its fields are set by {@link Stage}; tasks run at once. Never constructed. */
    static final class Client extends Minecraft {
        Sent sent;

        private Client(GameConfig config) { super(config); }

        @Override public void execute(Runnable task) { task.run(); }
        @Override public boolean isSameThread() { return true; }
        @Override public void tell(Runnable task) { task.run(); }
        @Override public void setScreen(@Nullable Screen next) {
            sent.add("screen " + (next == null ? "closed" : next.getClass().getSimpleName()));
            screen = next;
            if (next != null) next.init(this, getWindow().getGuiScaledWidth(), getWindow().getGuiScaledHeight());
        }
        @Override public boolean hasSingleplayerServer() { return false; }
        @Override public boolean isLocalServer() { return false; }
        @Override public boolean isPaused() { return false; }
        @Override public int getFps() { return 60; }
    }

    /** The connection: writes down what is sent. Never constructed. */
    static final class Wire extends ClientPacketListener {
        Sent sent;
        GameProfile profile;
        RecipeManager recipes;

        private Wire(Minecraft client, Connection connection, CommonListenerCookie cookie) { super(client, connection, cookie); }

        @Override public void send(Packet<?> packet) {
            sent.add(packet instanceof ServerboundCustomPayloadPacket own ? "payload " + own.payload() : "packet " + packet.getClass().getSimpleName());
        }
        @Override public GameProfile getLocalGameProfile() { return profile; }
        @Override public FeatureFlagSet enabledFeatures() { return FeatureFlags.DEFAULT_FLAGS; }
        @Override public RecipeManager getRecipeManager() { return recipes; }
        @Override public PlayerInfo getPlayerInfo(UUID id) { return null; }
        @Override public PlayerInfo getPlayerInfo(String name) { return null; }
    }

    /** What the player does with a menu: written down, not done. Never constructed. */
    static final class Hands extends MultiPlayerGameMode {
        Sent sent;

        private Hands(Minecraft client, ClientPacketListener connection) { super(client, connection); }

        @Override public void handleInventoryButtonClick(int containerId, int button) { sent.add("button " + button); }
        @Override public void handleInventoryMouseClick(int containerId, int slot, int button, ClickType type, Player player) {
            sent.add("slot " + slot + " " + button + " " + type);
        }
        @Override public boolean hasInfiniteItems() { return false; }
        @Override public boolean isServerControlledInventory() { return false; }
    }

    /** Says nothing. Never constructed. */
    static final class Quiet extends GameNarrator {
        private Quiet(Minecraft client) { super(client); }

        @Override public boolean isActive() { return false; }
        @Override public void say(Component message) {}
        @Override public void sayNow(Component message) {}
        @Override public void sayNow(String message) {}
        @Override public void clear() {}
    }

    static GameProfile profile() { return new GameProfile(new UUID(0x5150L, 0x1L), "Preview"); }

    /** An empty level that holds the blocks a scene puts in it. */
    static final class Place extends ClientLevel {
        private Chunks chunks;
        private final net.minecraft.world.scores.Scoreboard scores = new net.minecraft.world.scores.Scoreboard();   // a figure asks for its team

        @Override public net.minecraft.world.scores.Scoreboard getScoreboard() { return scores; }

        Place(ClientPacketListener wire, ResourceKey<Level> dimension, Holder<DimensionType> type, LevelRenderer renderer) {
            super(wire, new ClientLevel.ClientLevelData(net.minecraft.world.Difficulty.NORMAL, false, false), dimension, type, 2, 2,
                (Supplier<net.minecraft.util.profiling.ProfilerFiller>) () -> InactiveProfiler.INSTANCE, renderer, false, 0L);
            chunks = new Chunks(this);
        }

        @Override public ClientChunkCache getChunkSource() { return chunks == null ? super.getChunkSource() : chunks; }

        void put(BlockPos at, BlockState state, @Nullable BlockEntity machine) {
            LevelChunk chunk = chunks.at(at.getX() >> 4, at.getZ() >> 4);
            chunk.setBlockState(at, state, false);
            if (machine != null) chunk.setBlockEntity(machine);
        }
        void clear() { chunks.loaded.clear(); }
        // nothing is drawn of this level, so a changed block has nothing to redraw
        @Override public void setBlocksDirty(BlockPos at, BlockState before, BlockState after) {}
        @Override public void sendBlockUpdated(BlockPos at, BlockState before, BlockState after, int flags) {}
        @Override public RegistryAccess registryAccess() { return super.registryAccess(); }
    }

    private static final class Chunks extends ClientChunkCache {
        final Map<Long, LevelChunk> loaded = new HashMap<>();
        private final Place place;

        Chunks(Place place) {
            super(place, 2);
            this.place = place;
        }

        LevelChunk at(int x, int z) { return loaded.computeIfAbsent(ChunkPos.asLong(x, z), key -> new LevelChunk(place, new ChunkPos(x, z))); }
        @Override public LevelChunk getChunk(int x, int z, ChunkStatus status, boolean required) {
            return loaded.isEmpty() && !required ? null : at(x, z);
        }
    }
}
