package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.blockentity.kuentity.mio_icif_lathe;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_batch_crafter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_block_cutter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_induction_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_neutron_polymerizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_recycler_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.wiring.mio_icif_wireless_power_transmission_node;
import com.miophas.singularity_iteration.common.menu.producer.BlockCutterMenu;
import com.miophas.singularity_iteration.common.menu.producer.CentrifugeElcMenu;
import com.miophas.singularity_iteration.common.menu.producer.LatheMenu;
import com.miophas.singularity_iteration.common.menu.producer.MatterElcMenu;
import com.miophas.singularity_iteration.common.menu.producer.WasherElcMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;

/**
 * 0.1.11.376 (architecture audit P3 rollout, batch 1): the machines whose old block class only did what
 * {@link StandardMachineBlock} does (facing, lit state, menu, server ticker, comparator). Each entry keeps its old
 * block's comparator formula and way of opening the menu; registry IDs, block states and hardness are unchanged.
 * The loop sounds stay in the machine sound table.
 */
public final class StandardMachines {
    private StandardMachines() {}

    // Logistics: menus whose client side reads the block position.
    public static final MachineDefinition<mio_icif_sorter_elc> SORTER = MachineDefinition.of("producer/block_sorter_elc", 3.0f,
        mio_icif_block_entities.SORTER_ELC, mio_icif_sorter_elc::new, mio_icif_sorter_elc::tick).openedWithPos();
    public static final MachineDefinition<mio_icif_fluid_distributor_elc> FLUID_DISTRIBUTOR = MachineDefinition.of(
        "producer/block_fluid_distributor_elc", 3.0f, mio_icif_block_entities.FLUID_DISTRIBUTOR_ELC,
        mio_icif_fluid_distributor_elc::new, mio_icif_fluid_distributor_elc::tick).openedWithPos();
    public static final MachineDefinition<mio_icif_weighted_fluid_distributor_elc> WEIGHTED_FLUID_DISTRIBUTOR = MachineDefinition.of(
        "producer/block_weighted_fluid_distributor_elc", 3.0f, mio_icif_block_entities.WEIGHTED_FLUID_DISTRIBUTOR_ELC,
        mio_icif_weighted_fluid_distributor_elc::new, mio_icif_weighted_fluid_distributor_elc::tick).openedWithPos();
    public static final MachineDefinition<mio_icif_fluid_regulator_elc> FLUID_REGULATOR = MachineDefinition.of(
        "producer/block_fluid_regulator_elc", 3.0f, mio_icif_block_entities.FLUID_REGULATOR_ELC,
        mio_icif_fluid_regulator_elc::new, mio_icif_fluid_regulator_elc::tick).openedWithPos();
    public static final MachineDefinition<mio_icif_batch_crafter> BATCH_CRAFTER = MachineDefinition.of("producer/block_batch_crafter", 2.0f,
        mio_icif_block_entities.BATCH_CRAFTER, mio_icif_batch_crafter::new, mio_icif_batch_crafter::tick)
        .comparator(mio_icif_batch_crafter::getComparatorLevel).openedWithPos();
    public static final MachineDefinition<mio_icif_item_buffer_elc> ITEM_BUFFER = MachineDefinition.of("producer/block_item_buffer_elc", 3.0f,
        mio_icif_block_entities.ITEM_BUFFER_ELC, mio_icif_item_buffer_elc::new, mio_icif_item_buffer_elc::tick)
        .comparator(mio_icif_item_buffer_elc::getComparatorSignal);

    // Processing machines.
    public static final MachineDefinition<mio_icif_recycler_elc> RECYCLER = MachineDefinition.of("producer/block_recycler_elc", 3.0f,
        mio_icif_block_entities.RECYCLER_ELC_ENTITY_TYPE, mio_icif_recycler_elc::new, mio_icif_recycler_elc::tick)
        .comparator(recycler -> {   // 1..15: an empty recycler still gives 1, as its old block did
            var items = recycler.getItemHandler();
            int full = 0, total = items.getSlots();
            for (int i = 0; i < total; i++) if (!items.getStackInSlot(i).isEmpty()) full++;
            return (int) ((full / (float) total) * 14.0F) + 1;
        });
    public static final MachineDefinition<mio_icif_induction_elc> INDUCTION_FURNACE = MachineDefinition.of("producer/block_induction_elc", 3.0f,
        mio_icif_block_entities.INDUCTION_ELC_ENTITY_TYPE,
        (pos, state) -> new mio_icif_induction_elc(pos, state, mio_icif_block_entities.INDUCTION_ELC_ENTITY_TYPE.get()),
        mio_icif_induction_elc::tick)
        .comparator(induction -> MachineDefinition.filledSlots(induction.getItemHandler(), 15));
    public static final MachineDefinition<mio_icif_blast_furnace_elc> BLAST_FURNACE = MachineDefinition.of("producer/block_blast_furnace_elc", 3.0f,
        mio_icif_block_entities.BLAST_FURNACE_ELC_ENTITY_TYPE, mio_icif_blast_furnace_elc::new, mio_icif_blast_furnace_elc::tick);
    public static final MachineDefinition<mio_icif_neutron_polymerizer> NEUTRON_POLYMERIZER = MachineDefinition.of(
        "producer/block_neutron_polymerizer", 3.0f, mio_icif_block_entities.NEUTRON_POLYMERIZER_ENTITY_TYPE,
        mio_icif_neutron_polymerizer::new, mio_icif_neutron_polymerizer::tick);
    public static final MachineDefinition<mio_icif_centrifuge_elc> CENTRIFUGE = MachineDefinition.of("producer/block_centrifuge_elc", 3.0f,
        mio_icif_block_entities.CENTRIFUGE_ELC_ENTITY_TYPE,
        (pos, state) -> new mio_icif_centrifuge_elc(pos, state, mio_icif_block_entities.CENTRIFUGE_ELC_ENTITY_TYPE.get()),
        mio_icif_centrifuge_elc::tick)
        .comparator(centrifuge -> Math.min(15, MachineDefinition.filledSlots(centrifuge.getItemHandler(), 7)   // items 0-7
            + mio_icif_centrifuge_elc.heatSignal(centrifuge.getHeatStorage())))                                  // heat 0-8
        .menu(centrifuge -> new SimpleMenuProvider((id, inventory, player) -> new CentrifugeElcMenu(id, inventory, centrifuge),
            Component.translatable("container.mio_icif.centrifuge_elc")));
    public static final MachineDefinition<mio_icif_washer_elc> ORE_WASHER = MachineDefinition.of("producer/block_washer_elc", 3.0f,
        mio_icif_block_entities.WASHER_ELC_ENTITY_TYPE,
        (pos, state) -> new mio_icif_washer_elc(pos, state, mio_icif_block_entities.WASHER_ELC_ENTITY_TYPE.get()),
        mio_icif_washer_elc::tick)
        .comparator(washer -> Math.min(15, MachineDefinition.filledSlots(washer.getItemHandler(), 7)          // items 0-7
            + washer.getFluidAmount() * 8 / washer.getFluidCapacity()))                                          // water 0-8
        .menu(washer -> new SimpleMenuProvider((id, inventory, player) -> new WasherElcMenu(id, inventory, washer),
            Component.translatable("container.mio_icif.washer_elc")));
    public static final MachineDefinition<mio_icif_block_cutter> BLOCK_CUTTER = MachineDefinition.of("producer/block_block_cutter", 3.0f,
        mio_icif_block_entities.BLOCK_CUTTER_ENTITY_TYPE,
        (pos, state) -> new mio_icif_block_cutter(pos, state, mio_icif_block_entities.BLOCK_CUTTER_ENTITY_TYPE.get()),
        mio_icif_block_cutter::tick)
        .menu(cutter -> new SimpleMenuProvider((id, inventory, player) -> new BlockCutterMenu(id, inventory, cutter),
            Component.translatable("container.mio_icif.block_cutter")));
    public static final MachineDefinition<mio_icif_lathe> LATHE = MachineDefinition.of("producer/block_lathe", 3.0f,
        mio_icif_block_entities.LATHE_ENTITY_TYPE,
        (pos, state) -> new mio_icif_lathe(pos, state, mio_icif_block_entities.LATHE_ENTITY_TYPE.get()), mio_icif_lathe::tick)
        .menu(lathe -> new SimpleMenuProvider((id, inventory, player) -> new LatheMenu(id, inventory, lathe),
            Component.translatable("container.mio_icif.lathe")));
    public static final MachineDefinition<mio_icif_matter_elc> MATTER_GENERATOR = MachineDefinition.of("producer/block_matter_elc", 3.0f,
        mio_icif_block_entities.MATTER_ELC_ENTITY_TYPE,
        (pos, state) -> new mio_icif_matter_elc(pos, state, mio_icif_block_entities.MATTER_ELC_ENTITY_TYPE.get()),
        mio_icif_matter_elc::tick)
        .comparator(matter -> matter.getUuMatterAmount() * 15 / matter.getUuMatterCapacity())   // stored UU matter
        .menu(matter -> new SimpleMenuProvider((id, inventory, player) -> new MatterElcMenu(id, inventory, matter),
            Component.translatable("container.mio_icif.matter_elc")));

    // Power: no menu, a click does nothing.
    public static final MachineDefinition<mio_icif_wireless_power_transmission_node> WIRELESS_NODE = MachineDefinition.of(
        "wiring/block_wireless_power_transmission_node", 3.0f, mio_icif_block_entities.WIRELESS_POWER_TRANSMISSION_NODE,
        mio_icif_wireless_power_transmission_node::new, mio_icif_wireless_power_transmission_node::tick).noMenu();

    public static final List<MachineDefinition<?>> ALL = List.of(SORTER, FLUID_DISTRIBUTOR, WEIGHTED_FLUID_DISTRIBUTOR,
        FLUID_REGULATOR, BATCH_CRAFTER, ITEM_BUFFER, RECYCLER, INDUCTION_FURNACE, BLAST_FURNACE, NEUTRON_POLYMERIZER, CENTRIFUGE,
        ORE_WASHER, BLOCK_CUTTER, LATHE, MATTER_GENERATOR, WIRELESS_NODE);
}
