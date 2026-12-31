---
navigation:
  title: "Sound"
  icon: mio_icif:armor/item_soundproof_earmuffs
  parent: index.md
  position: 16
---

# Sound

Machines sound through the building. Walls, doors, windows and rooms change what you hear.
The sound of a machine follows its real state. You can hear load, speed, material and faults without the window of the machine.

## What a machine tells you

| You hear | It means |
|---|---|
| The machine gets up to speed | It has power and work |
| A click, then a long run down | The machine has no power |
| A dull knock, then a fast stop | The output is full |
| No more clicks from a machine that starts and stops | Its power is too low. It clicks again when it stays stopped |
| A brighter sound | The machine is overclocked |
| Single ticks from hot metal | A furnace, a boiler or a turbine changes its temperature |
| Flow in a pipe or a tank | Fluid moves in it now |
| Single drops in a pipe or a tank | The flow is very small |
| A generator or a turbine that hums more | It has a higher load |
| A different sound from a macerator | It grinds a different material: stone, coal, ore, crystal, metal or soft items |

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

## Suits, Wingmen and tools

Each drive has its own voice. You hear the thrust, the boost, the brake and a failed thruster.
You hear your own suit from the inside. Other players hear it from the outside, with distance, walls and speed.
Water lets only low sound through. A fast dive makes a splash at the surface, and thrusters churn the water.
A full nano suit has a deep mechanical pulse. A full quantum suit has a clear, even tone. An eclipse suit has a very low tone. Wingmen in these suits sound the same.

| You hear | It means |
|---|---|
| A drive that becomes uneven | A thruster has damage |
| Sparks and knocks from a drive | A thruster or the core has damage |
| A drive that dies in the air | The suit or the Wingman has no power |
| A sharp crack, then sparks | A part of a Wingman has failed |
| A burst and a fall of small pieces | The shield of a Wingman is gone |
| A swing, then a dull blow | A Wingman strikes with a fist or a weapon |
| Five tones that go up | The finisher charges. Each tone is one fifth |
| A release of pressure, a flow, then a valve | Your suit cools after an overheat or an eclipse. At the valve it is ready again |
| A drill that becomes deeper | It cuts deepslate |
| A drill that rings | It cuts ore |

## The squad radio

A short tone and one line of text tell you what the squad does. The server sends a line only when it is true.

| Line | When |
|---|---|
| Drive fault, breaking off | A thruster or the core has failed. The Wingman flies home |
| Has taken over the guard | The guard has left and a different Wingman is in its place |
| Dangerous fall detected | A Wingman flies to you before you hit the ground |
| Has left the hangar | A reserve suit is on the way |
| Eclipse over | The eclipse of your suit has ended |
| All units back in formation | All Wingmen are near you again after they were far away |

One line plays at a time. A rescue comes first. The radio does not repeat a line in a short time.
Targets, kills and usual answers have text and no tone.

## Settings

- The Blocks slider of the game changes the volume of all machines.
- The client config of the mod has a volume for machines, a switch for the acoustics and a switch for all machine sounds.
- The client config has a volume for the jetpacks, for the Wingman drives and for the radio tones. Volume 0 turns a tone off and keeps the text.
- The option `wingman_voice` lets the computer read the radio lines aloud. It is off by default.
- <ItemLink id="mio_icif:armor/item_soundproof_earmuffs" /> mute machines while you wear them.
- The command `/si_acoustics` shows what you hear now. `/si_acoustics material` names the material of the block in front of you.
