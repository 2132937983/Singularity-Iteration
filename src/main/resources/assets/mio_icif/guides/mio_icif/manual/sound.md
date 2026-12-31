---
navigation:
  title: "Machine sound"
  icon: mio_icif:armor/item_soundproof_earmuffs
  parent: index.md
  position: 16
---

# Machine sound

Machines sound through the building. Walls, doors, windows and rooms change what you hear.
The sound of a machine follows its real state. You can hear load, speed, material and faults without the window of the machine.

## What a machine tells you

| You hear | It means |
|---|---|
| The machine gets up to speed | It has power and work |
| A click, then a long run down | The machine has no power |
| A dull knock, then a fast stop | The output is full |
| A brighter sound | The machine is overclocked |
| Single ticks from hot metal | A furnace, a boiler or a turbine changes its temperature |
| Flow in a pipe or a tank | Fluid moves in it now |

A machine that runs for a long time without a change becomes quieter. Look at the machine to hear it in full again.

## Build with sound

| Wall, one block thick | Low hum | Details |
|---|---|---|
| Reinforced stone, stone, metal | Strong loss | Strong loss |
| Earth | Strong loss | Strong loss |
| Wool | Small loss | Strong loss |
| Glass, planks | Small loss | Medium loss |
| Wooden door | Almost no loss | Medium loss |
| Open door | No loss | No loss |

1. Put the control room behind stone. Add a glass window to see the hall.
2. Close the door to remove the details. The low hum of the plant stays.
3. Put wool on the walls and the ceiling to make a room less loud.
4. Heavy machines shake the floor. Put wool below them to keep the hum out of the next room.

## Settings

- The Blocks slider of the game changes the volume of all machines.
- The client config of the mod has a volume for machines, a switch for the acoustics and a switch for all machine sounds.
- <ItemLink id="mio_icif:armor/item_soundproof_earmuffs" /> mute machines while you wear them.
- The command `/si_acoustics` shows what you hear now. `/si_acoustics material` names the material of the block in front of you.
