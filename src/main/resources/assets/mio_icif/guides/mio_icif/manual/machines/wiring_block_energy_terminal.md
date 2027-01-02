---
navigation:
  title: "Energy Management Terminal"
  icon: mio_icif:wiring/block_energy_terminal
  parent: power.md
  position: 11
item_ids:
  - mio_icif:wiring/block_energy_terminal
---

# Energy Management Terminal

<Row>
  <BlockImage id="mio_icif:wiring/block_energy_terminal" scale="3" />
</Row>

## Function

The terminal monitors generation, consumption and storage of the attached cable network.
The terminal uses no EU and adds no load to the network.
The GUI can switch off a device. A switched-off device has no input and no output.

Since 0.1.10.22 the Panel button opens the grid monitoring panel (full screen, five tabs):

- **Overview**: generation, consumption, storage and margin, the trends, the supply by source class (must-run, fuel, storage), the critical loads and the engine time of this network.
  The line at the top tells the state of the network in one sentence: a fault, too little generation, a part between the generators and the machines that limits the flow, or the time until the storage is empty or full. Click it to go to the device. Below it, one button sets the order of the sources and one button sets the reserve of the `smart` order (click: more, right click: less). See [Power transmission and storage](../power.md).
  The margin is the power that the generators can still add to what the machines and the cables use now. Click the trend to change between the last two minutes and the last two hours. The terminal keeps the two hours when you save the world.
- **Analysis**: where the energy comes from, where it goes, and what limits the network. Each kind of device has one line: the number of devices and their power.
  The right column tells the risks (a packet that a cable or machine cannot bear), the limits (a transformer or storage block at its maximum) and what to add. A number in the advice uses the power that the same device gives or takes here now.
- **Diagram**: one bus per sub-network, with transformers, storage blocks and open breakers between the buses.
- **Devices**: every device. Set the priority of a machine or storage block here: critical, normal or deferrable. When the energy is too little, deferrable devices stop first and critical devices last.
- **Protection**: breaker and fuse cables with their state and settings (Reset for a breaker), and the alarm log: trips, lockouts, blown fuses, melted cables, exploded machines and critical loads without energy.

A figure that comes from an unloaded chunk or from an earlier second is marked. The terminal does not show it as a current value.

## Technical data

This block uses no EU.

## Procedure

1. Place the terminal next to a cable of the network.
2. Right-click the terminal to open the GUI.
3. Select Local to show only this network; Global (the default) goes through transformers and storage blocks and shows the networks behind them. A device's tooltip says why it has no power, and the alarm for a critical load that is short names the reason.
4. Click the switch of a device to cut the device from the network.
5. Click Panel for the monitoring panel. Click the priority of a device to change it.

## Recipe

<RecipesFor id="mio_icif:wiring/block_energy_terminal" fallbackText="-" />
