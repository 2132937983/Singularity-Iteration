package example.sicore;

import com.miophas.singularity_iteration.core.api.energy.EnergyNodeProfile;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreCapabilityRegistration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 0.1.11.473: a power station that grows, as an addon would write it: {@link StationController} (the plan, the account and the
 * generators), {@link StationOutput} (a strong source) and {@link StationStoragePort} (a battery). Everything here uses the
 * public API and the prefab classes only.
 */
public final class StationExample {
    private StationExample() {}
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CoreExampleMod.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CoreExampleMod.ID);

    public static final DeferredBlock<Block> CONTROLLER = BLOCKS.register("station_controller", ControllerBlock::new);
    public static final DeferredBlock<Block> OUTPUT = BLOCKS.register("station_output", () -> new PortBlock(StationOutput::new));
    public static final DeferredBlock<Block> STORAGE_PORT = BLOCKS.register("station_storage_port", () -> new PortBlock(StationStoragePort::new));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationController>> CONTROLLER_ENTITY =
        ENTITIES.register("station_controller", () -> BlockEntityType.Builder.of(StationController::new, CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationOutput>> OUTPUT_ENTITY =
        ENTITIES.register("station_output", () -> BlockEntityType.Builder.of(StationOutput::new, OUTPUT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationStoragePort>> STORAGE_PORT_ENTITY =
        ENTITIES.register("station_storage_port", () -> BlockEntityType.Builder.of(StationStoragePort::new, STORAGE_PORT.get()).build(null));

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(CoreExampleMod.ID, path); }

    static void register(IEventBus bus) {
        // a generator gives before batteries do; a storage port charges and discharges as a battery
        EnergyNodeRegistry.register(id("station_output"), EnergyNodeProfile.generator(StationOutput.PACKET));
        EnergyNodeRegistry.register(id("station_storage_port"), EnergyNodeProfile.storage(StationStoragePort.PACKET));
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            CoreCapabilityRegistration.registerComponent(event, OUTPUT_ENTITY.get());
            CoreCapabilityRegistration.registerComponent(event, STORAGE_PORT_ENTITY.get());
        });
    }

    private static final class ControllerBlock extends Block implements EntityBlock {
        private ControllerBlock() { super(BlockBehaviour.Properties.of().strength(2)); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StationController(pos, state); }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide || type != CONTROLLER_ENTITY.get()) return null;
            return (world, pos, current, tile) -> ((StationController) tile).serverTick();
        }
    }

    /** A port needs no ticker. */
    private static final class PortBlock extends Block implements EntityBlock {
        private final BlockEntityType.BlockEntitySupplier<BlockEntity> factory;
        private PortBlock(BlockEntityType.BlockEntitySupplier<BlockEntity> factory) { super(BlockBehaviour.Properties.of().strength(2)); this.factory = factory; }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return factory.create(pos, state); }
    }
}
