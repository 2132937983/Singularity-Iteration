package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.prefab.blockentity.PersistentBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.293: the hangar pad. Checks the 3 x 3 x 3 structure once a second, keeps the link to its Armory (same dimension,
 * within {@link HangarRules#RANGE} blocks) and tells the clients which racks carry a suit. The suits stay in the Armory; the
 * hangar only shows them, services them faster and launches them.
 */
@SuppressWarnings("null")
public class ArmoryHangarBlockEntity extends PersistentBlockEntity {
    @Nullable private BlockPos armory;
    private boolean formed;
    /** Bit {@code i}: rack {@code i} carries suit {@code i} (server: recomputed every second; synced). */
    private int rackMask;
    private int missing, blocked;

    public ArmoryHangarBlockEntity(BlockPos pos, BlockState state) {
        super(ArmoryRegistry.HANGAR_ENTITY.get(), pos, state);
    }

    public boolean formed() { return formed; }
    @Nullable public BlockPos armoryPos() { return armory; }
    public int rackMask() { return rackMask; }
    public boolean linkedTo(BlockPos pos) { return armory != null && armory.equals(pos); }

    public net.minecraft.core.Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(ArmoryHangarBlock.FACING) ? state.getValue(ArmoryHangarBlock.FACING) : net.minecraft.core.Direction.NORTH;
    }

    /** Where Wingmen take off and land: just above the pad. */
    public Vec3 padTop() {
        return Vec3.atCenterOf(worldPosition).add(0, 0.55, 0);
    }

    /** Where the pieces of suit {@code set} launch from: the chest of the suit on its rack. */
    public Vec3 rackPoint(int set) {
        double[] m = HangarRules.rackOffset(set);
        double[] w = HangarRules.toWorld(m[0], m[1], facing());
        return new Vec3(worldPosition.getX() + 0.5 + w[0], worldPosition.getY() + HangarRules.FLOOR + 1.3 * HangarRules.SUIT_SCALE,
            worldPosition.getZ() + 0.5 + w[1]);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArmoryHangarBlockEntity hangar) {
        if (level.getGameTime() % 20 != Math.floorMod(pos.asLong(), 20)) return;
        hangar.checkStructure();
        hangar.refresh();
    }

    /** Server: checks the structure; syncs when it formed or broke. */
    void checkStructure() {
        if (level == null) return;
        int miss = 0, block = 0;
        for (BlockPos p : HangarRules.decks(worldPosition)) if (!level.getBlockState(p).is(ArmoryRegistry.HANGAR_DECK.get())) miss++;
        for (BlockPos p : HangarRules.posts(worldPosition)) {
            BlockState post = level.getBlockState(p);
            if (!(post.getBlock() instanceof ArmoryHangarPostBlock b)) miss++;
            else if (b.shaped(post, level, p) != post) level.setBlock(p, b.shaped(post, level, p), Block.UPDATE_CLIENTS);   // 0.1.11.306: posts of older worlds
        }
        for (BlockPos p : HangarRules.inside(worldPosition)) if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) block++;
        missing = miss;
        blocked = block;
        boolean now = miss == 0 && block == 0;
        if (now != formed) {
            formed = now;
            changed();
        }
    }

    @Nullable
    private mio_icif_armory linkedArmory() {
        if (armory == null || level == null || !level.isLoaded(armory)) return null;
        return level.getBlockEntity(armory) instanceof mio_icif_armory a ? a : null;
    }

    /** Server: drops a link that the Armory gave to another hangar; recomputes the racks. */
    void refresh() {
        if (level == null || armory == null) {
            setRacks(0);
            return;
        }
        if (!level.isLoaded(armory)) return;
        mio_icif_armory a = linkedArmory();
        if (a == null || !worldPosition.equals(a.hangarPos())) {
            armory = null;
            setRacks(0);
            changed();
            return;
        }
        int mask = 0;
        if (formed) for (int set = 0; set < HangarRules.RACKS; set++) if (a.podFor(set) == null) mask |= 1 << set;
        setRacks(mask);
    }

    private void setRacks(int mask) {
        if (mask == rackMask) return;
        rackMask = mask;
        changed();
    }

    void useRemote(Player player, ItemStack remote) {
        GlobalPos target = remote.get(ArmoryComponents.TARGET.get());
        // 0.1.11.307 (audit S7): only the owner of the linked Armory (or an operator) may unlink or relink this hangar
        mio_icif_armory linked = linkedArmory();
        if (linked != null && !linked.isOwner(player) && !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            player.sendOverlayMessage(Component.translatable("message.siteration.hangar.not_owner"));
            return;
        }
        if (player.isShiftKeyDown() || target == null) {
            if (armory != null) {
                release();
                armory = null;
                rackMask = 0;
                player.sendOverlayMessage(Component.translatable("message.siteration.hangar.unlinked"));
                changed();
            }
            return;
        }
        boolean same = level != null && target.dimension().equals(level.dimension());
        if (!same || target.pos().distSqr(worldPosition) > (double) HangarRules.RANGE * HangarRules.RANGE) {
            player.sendOverlayMessage(Component.translatable("message.siteration.hangar.too_far", HangarRules.RANGE));
            return;
        }
        if (!(level.getBlockEntity(target.pos()) instanceof mio_icif_armory a)) return;
        if (!a.isOwner(player)) {
            player.sendOverlayMessage(Component.translatable("message.siteration.armory.owned", a.ownerName()));
            return;
        }
        armory = target.pos().immutable();
        a.registerHangar(worldPosition);
        refresh();
        player.sendOverlayMessage(Component.translatable("message.siteration.hangar.linked"));
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.4F);
        changed();
    }

    /** Server: gives up the Armory's hangar link (unlinked or broken). */
    void release() {
        mio_icif_armory a = linkedArmory();
        if (a != null) a.releaseHangar(worldPosition);
    }

    /** The state for an empty-hand use. */
    Component status() {
        if (!formed) return Component.translatable("message.siteration.hangar.unformed", missing, blocked);
        if (armory == null) return Component.translatable("message.siteration.hangar.no_link");
        return Component.translatable("message.siteration.hangar.ok", Integer.bitCount(rackMask));
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ------------------------------------------------------------------ persistence & sync
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeShared(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        armory = tag.contains("Armory") ? BlockPos.of(tag.getLongOr("Armory", 0L)) : null;
        formed = tag.getBooleanOr("Formed", false);
        rackMask = tag.getIntOr("Racks", 0);
    }

    private void writeShared(CompoundTag tag) {
        if (armory != null) tag.putLong("Armory", armory.asLong());
        tag.putBoolean("Formed", formed);
        tag.putInt("Racks", rackMask);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        writeShared(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        release();
        super.preRemoveSideEffects(pos, state);
    }

}
