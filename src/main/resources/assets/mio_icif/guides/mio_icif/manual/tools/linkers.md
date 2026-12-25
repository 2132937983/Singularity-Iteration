---
navigation:
  title: "Link Tools, Settings Card and Power Units"
  icon: mio_icif:normal/item_freq
  parent: tools.md
  position: 9
item_ids:
  - mio_icif:normal/item_freq
  - mio_icif:normal/item_settings_card
  - mio_icif:item_electric_wireless_manager
  - mio_icif:item_tool_power_unit
  - mio_icif:item_tool_power_unit_small
---

# Link Tools, Settings Card and Power Units

## Frequency transmitter

The <ItemLink id="mio_icif:normal/item_freq" /> pairs two teleporters: right-click the first, then the second. Right-click the air to clear. Both must be in one dimension, and the first one's chunk must be loaded. You need the right to change both.

## Wireless manager

The <ItemLink id="mio_icif:item_electric_wireless_manager" /> sets the target of a wireless power node:

1. Sneak + right-click a block that stores EU to record it as the target.
2. Right-click a wireless power node; the node starts sending to the target.

Each action costs 10 EU. Target and node must be in one dimension. Changing a node needs the right to change it.

## Machine Settings Card

The <ItemLink id="mio_icif:normal/item_settings_card" /> carries the settings of a machine to others of the same kind. It never copies items, energy, fluids, owners or access rights.

1. Sneak + right-click a machine to copy its settings. The card holds 6 records.
2. Look at another machine of that kind. The screen lists what would change.
3. Right-click it to paste.

Right-click the air to open the card. There you can:

- choose a record, name it or delete it. A new copy never replaces a record with a name;
- clear the tick of a line that you do not want to paste;
- choose "First settings" to set machines back to their first settings;
- choose a reach of 2 to 16 blocks. The first click on a machine then only shows the box and how many machines would change. A second click within 10 seconds pastes, to at most 256 machines. Machines that you may not change are skipped;
- undo the last paste, up to 8 times.

In a machine window, Ctrl+C copies the settings, Ctrl+V pastes them and Ctrl+Z undoes the last paste. This needs no card.

## Power units

The <ItemLink id="mio_icif:item_tool_power_unit" /> and the <ItemLink id="mio_icif:item_tool_power_unit_small" /> are crafting parts of electric tools; their charge goes into the result.
