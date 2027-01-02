---
navigation:
  title: "Power transmission and storage"
  icon: mio_icif:wiring/block_mfe
  parent: index.md
  position: 12
---

# Power transmission and storage

Cables move EU between blocks. Transformers change the voltage tier.
Storage blocks keep EU and charge items.

## Cables

| Cable | Tier | Largest packet | Insulation for no shock | Line loss* |
|---|---|---|---|---|
| Tin (Low-Voltage) | LV | 32 EU | 1 layer | 0.2 EU |
| Iron (Medium-Voltage) | MV | 128 EU | 1 layer | 0.2 EU |
| Copper (High-Voltage) | HV | 512 EU | 2 layers | 0.4 EU |
| Gold (Extra-High-Voltage) | EV | 2,048 EU | 3 layers | 0.8 EU |
| Glass fibre (IV) | IV | 8,192 EU | never shocks | 0.025 EU |
| Superconducting | any | no limit | never shocks | none |
| Detector, splitter, breaker, fuse | IV | 8,192 EU | never shock | 0.5 EU |

- **The rating is the largest packet, not a flow limit.** A tin cable carries any number of packets of up to 32 EU each tick. A larger packet melts the cable, and then the machine behind it does not explode; a machine explodes on a packet above its input tier. Use a transformer between tiers.
- **Line loss.** *Set by the server option `lineLossModel`; a new install defaults to `proportional` (since 0.1.11.279): each full packet loses the amount in the table per block, a partial packet proportionally less, and the source pays the loss; a route that would lose all of it sends nothing. For example LV power over 16 tin cables costs 10 % more; stepped up to MV over iron it costs 2.5 %. A config file made before 0.1.11.279 still says `lossless` (no loss; the loss values only choose between two routes). The cable tooltip shows the server's current setting.
- **Shock.** A bare or partly insulated cable hurts living things within 1.5 blocks while it carries a packet above what its insulation absorbs: bare tin 8 EU, bare iron, copper and gold 32 EU, each layer four times more (1 layer 32 / 128, 2 layers 512, 3 layers 2,048). The damage is (packet − absorption) / 64, rounded up, per tick. The item tooltip of each cable says when it shocks.
- **Insulation.** Rubber on a cable adds a layer; the Cable Cutter takes one off and gives the rubber back. Neither works through construction foam or a wall.
- **Colours.** Dye an insulated cable to keep two lines apart: two dyed cables connect only when they have the same colour; an undyed (black) cable connects to every colour.
- **Long lines.** A line is cut where it crosses a chunk that does not tick (outside the loaded area); both sides keep working. Keep the whole route chunk-loaded. The meter's HUD warns about cables in such chunks.
- **Measuring.** The EU Meter on a cable shows the EU that went through that cable this tick and its largest packet. `/mio_icif grid` (operators) shows the health of the grid: rebuilds, quarantined chunks, cables in chunks that do not tick.

## Server load of the energy network

- An operator can type /mio_icif perf to see the server tick, and for each dimension the time that the energy network takes per tick (median, 95th percentile, maximum of the last 256 ticks).
- Deliveries through cables use a cached profile of their path: the lowest fuse, insulation and shock limits. A delivery below all of them needs no visit of each cable. Fuses, stripped insulation and shocks happen exactly as before.
- Cables do not tick. A cable that carried energy in the last second counts as powered.
- /mio_icif perf also shows the load of the last 100 ticks, per tick: block entity changes that update their neighbours, client updates, lamp checks, neighbour lookups and how many came from the cache, and machine ticks saved by the idle sleep.
- A line with more than 32 sources or more than 128 loads is settled whole, in one step (since 0.1.11.472). Each machine of one priority gets its share in the same tick, and takes it from the nearest source that has energy left. The rules are those of a small network.
- When a packet of such a line is too big for a cable or a machine, or a breaker is about to trip, that line goes back to windows of at most 32 sources for this tick. Meltdowns, explosions and trips thus happen as on a small network. The server option `EnergyNet.largeNetworkClearing` = `off` uses windows for all lines.
- Limits for the windows: the network of a dimension settles at most 128 windows a tick; after 8 windows it stops when 8 ms have passed, and it also stops when the route search budget runs out. Sources that did not get their turn keep their energy in their own store and the next tick goes on where this one stopped. /mio_icif perf shows, for each dimension, how many ticks of the last minute did not finish and how often each limit stopped one; machines short of power for this reason show "The network did not reach this machine in time". For a very large network, splitting it into separate smaller networks helps most.

## How power is shared

Every tick the grid shares the power of generators and storage among loads and storage in this order (since 0.1.11.276):

1. By priority, highest first: critical, normal, deferrable (set per block in the Energy Terminal). Most blocks are normal until you choose. The Chunk Loader, the Tesla Coil and the Sky Patrol Star Array are critical from the start (since 0.1.11.475).
2. Within one priority: first each load's priority input per tick, then each storage block's priority input per tick; then the loads fill their internal buffers, and last the storage fills its remaining room.

So when power is short, blocks of higher priority get it first. Within one priority, machines get what they need to run and storage still gets its own share, so machines with huge buffers (a Molecular Transformer, a fusion start-up) no longer keep storage empty.

The priority input per tick is not a limit: when there is surplus, a block can take more packets in a tick, as long as each packet stays within its voltage tier (a bigger packet overloads it).

The order of the sources is the server config `dispatchMode`:

- `merit` (default): must-run sources first (solar, wind, water, nuclear...), then fuel generators, storage last; fuel generators also charge storage. So batteries only cover what the must-run sources and the fuel generators together cannot.
- `economic`: must-run sources, then storage, then fuel generators; fuel only covers the shortfall and never charges storage. Good for a generator kept as a backup.
- `smart` (since 0.1.11.455): must-run sources, then storage above the reserve, then fuel generators, then the rest of the storage. Fuel generators charge the storage only up to the reserve (50 % by default). The sun and the wind fill the remaining room. Thus fuel burns only when it is necessary, and the storage keeps a reserve for the night.

The smart order does two more things (since 0.1.11.475):

- **Emergency reserve**: while the network has a critical machine, the last 10 % of the storage is for critical machines only. The other machines wait until there is more.
- **Reactors follow the load**: a fission or fusion reactor burns its fuel even when nobody takes the energy. In the smart order it saves the fuel instead. When the storage is full, a fission reactor burns fewer feeds or rests for some cycles. A fusion reactor lowers its feed to 12 steps at the least, so the plasma never goes out. Both go back up when energy is needed. They never go above the feed that you set, and redstone and SCRAM work as always.

The [flywheel](machines/wiring_block_flywheel.md) and the [superconducting coil store](machines/wiring_block_smes.md) have a place of their own in every order (since 0.1.11.476): the network uses them last and fills them first. They cover short peaks that the other sources cannot carry.

In every other order a reactor runs at the feed that you set. Its screen tells how much of its energy is lost.

Each network can have its own order: use the order button on the Overview page of the Energy Terminal panel. The server config `dispatchMode` applies to all networks without an order of their own.

## Several lines: the substation

A transformer joins two lines and works in one direction. A [substation](machines/wiring_block_substation.md) joins as many lines as it has cabinets (since 0.1.11.477). It finds the right voltage for each line, and energy goes where it is needed. Use it where several generators, stores and factories shall help each other. For one machine or one fixed step of voltage a transformer stays the cheap and simple choice.

## Grid view: see where the energy goes

When something needs a check, open the grid view and the cables round you show what really flows through them (since 0.1.11.478). It is a layer of the [lattice view](lattice.md): look at a machine that lacks power, and the way back to the cause is drawn in the world.

There are two ways to open it:

- Hold the [multimeter](tools/scanners.md) with its energy probe and right-click the air. Do it again to close the view.
- Hold the command wheel key (X) and choose "Grid view" on the Gear page. You need the multimeter on you, or a nano or quantum helmet on your head.

What you see:

- **The colour is the voltage.** Green is LV; blue and violet are higher. A grey line carries nothing.
- **The width is the flow.** A wider line carries more.
- **The bright marks and the arrows are the direction.** They run from what gives energy to what takes it.
- **An amber block gives all it can.** More is wanted behind it: this is the bottleneck.
- **Red needs you.** A machine has stopped, or the voltage is too high and would melt a cable or blow up a machine.

Look at a cable or a device and its readings appear beside it. Its line stays in front and the others step back.

The view closes when you are hurt, strike or put the meter away. It reaches 24 blocks by default. A server can set `energy_grid.view_range` from 0 to 48; 0 turns the view off. While nobody looks, the server does not work these flows out.

## Why a machine has no power

When a machine has no power or too little, a strip appears above its screen and its status lamp changes colour. Hover over the strip, the lamp or the energy display to see the reason, what the machine received and needed in the last second, and what to do. The EU meter shows this line whenever you right-click a machine with it, and Jade shows it too. The energy terminal's device list uses the same reasons, and its alarm for a critical load that is short names the reason.

The possible answers:

- **Switched off**: an energy terminal turned it off.
- **Grid full**: this dimension already has 65,536 grid endpoints, the limit, so this block was not connected.
- **Not connected**: no cable or energy block touches any of its six faces.
- **Line open**: on the way to the power there is a tripped or locked-out breaker, a blown fuse or a switch that is off.
- **Part of the grid unloaded**: the grid runs into unloaded chunks, and the loaded part has no source.
- **No source**: the grid has no generator and no storage.
- **Sources not producing**: the generators make nothing right now, and the storage is empty.
- **Not reached in time**: in most ticks of the last second, the network stopped before the sources that would supply it had their turn (see the settlement limits under "Server load of the energy network").
- **Line loss**: only with proportional line loss, when the loss on the way eats the whole packet.
- **Transformer at its limit**: a transformer on the way passes all it can, and there is more energy behind it. Place a second one beside it.
- **Storage at its limit**: the storage has energy but sends all it can in a tick.
- **Wrong side**: the energy is behind a transformer or a storage block whose output side looks the other way.
- **Kept for critical machines**: the storage is below 10 %, and the smart order keeps the rest.
- **Outranked**: power is short, and loads of a higher priority took it first.
- **Not enough power**: over the last second the machine received less than 90 % of what it needed. Within a stage the grid first fills the blocks that need little and splits the rest evenly, not in proportion to need.

A machine whose store is full and that is not using power shows "Store full". This is not a fault.

## Blocks of other mods (FE)

The SI grid exchanges Forge Energy (FE) with the blocks of other mods next to its cables, at 4 FE per EU both ways (no loss, like Mekanism). Since 0.1.11.1:

- The grid settles these blocks in its fair round, with SI machines and storage. A machine of another mod that only receives is a load: it shares with the SI machines of its priority (since 0.1.11.276; before, it came last with the storage). A generator of another mod that gives FE when asked supplies the grid like an SI generator. FE enters the grid at voltage 0: it never melts a cable and needs no transformer.
- A battery of another mod (it takes and gives FE) goes one way a tick: it charges while there is surplus and supplies loads while they are short, and it can charge full and run empty (since 0.1.11.276; before, it charged to 90 % and supplied down to 10 %). It supplies loads only. It never charges SI storage. Thus energy does not go back and forth between it and SI storage.
- SI cables do not take FE. A block of another mod that only pushes FE (it gives no FE when asked) must touch an SI machine or a grid-tie interface.
- SI cables do not connect to the cables of other mods (block tag `mio_icif:foreign_energy_cables`, or a block id with cable, duct, conduit, transmitter, wire or energy_pipe). To connect a network of another mod, use a grid-tie interface (export, import or bidirectional). GregTech and Modern Industrialization cables stay connected (EU, 1 EU = 1 EU).
- A machine with a Joule view (Mekanism) keeps the part of a transfer below 1 EU for the next transfer. Small flows arrive in full.
- `/mio_icif perf` shows the FE per tick moved by grid-tie interfaces, given to and taken from the blocks of other mods, and the neighbour probes.

## Server options

- Common config `EnergyNet.enableVoltageOverload` (on by default): when off, cables no longer melt, insulation is not stripped, nothing shocks and machines do not explode; power still flows.
- In the core config `core.ini`, section `[energynet]`, machine explosions (`enableEnetExplosions`), cable meltdown (`enableEnetCableMeltdown`) and shocks (`enableEnetShockDamage`) can be turned off one by one; with the main switch off none of them happen.
- `EnergyNet.lineLossModel`: `proportional` (default of a new config file) or `lossless` (the default before 0.1.11.279; an existing config file is not changed).
- `EnergyNet.dispatchMode`: `merit` (default), `economic`, `smart`, or `rotation` (the order before 0.1.10.22, kept only for old worlds).
- `EnergyNet.naturalPriorities` (on by default): when off, every block is normal until a player chooses, as before 0.1.11.475.
- `EnergyNet.largeNetworkClearing`: `auto` (default) settles large lines whole, `off` always uses windows.
- Each dimension has at most 65,536 grid endpoints and 100,000 cable blocks; anything past that is not connected.

<SubPages id="power.md" icons={true} alphabetical={true} />
