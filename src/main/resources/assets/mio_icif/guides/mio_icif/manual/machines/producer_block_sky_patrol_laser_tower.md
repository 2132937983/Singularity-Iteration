---
navigation:
  title: "Sky Patrol Star Array"
  icon: mio_icif:producer/block_sky_patrol_laser_tower
  parent: machines.md
  position: 59
item_ids:
  - mio_icif:producer/block_sky_patrol_laser_tower
---

# Sky Patrol Star Array

<Row>
  <BlockImage id="mio_icif:producer/block_sky_patrol_laser_tower" scale="3" />
</Row>

## Function

Ten crystals lie in the deck of the Sky Patrol Star Array. They rise when the array finds a target, and fire 10 ticks later.
The light of the ten crystals has the same phase. All crystals fire at the same time, and with one target all beams meet in one point.
One volley hits up to 10 targets in line of sight. Each hit costs EU.
The default scan box reaches 32 blocks in each direction. The GUI extends the box up to 64 blocks.
Blacklist mode attacks hostile mobs except listed ones. Whitelist mode attacks only listed mobs, tags and players.

## Technical data

<SiSpecs id="mio_icif:producer/block_sky_patrol_laser_tower" />

## Procedure

1. Place the array at a position with a clear view of the area.
2. Connect an HV cable to the machine.
3. Open the GUI and set the horizontal and vertical range.
4. Select the targeting mode and add entries to the list.

## Notes

- The upgrade bay accepts Overclocker, Transformer, Energy Storage and Redstone Signal Inverter Upgrades.
- An Overclocker Upgrade increases the damage per second to one target by about 43%. Each hit then costs 50% more EU.
- The turret hits the same target every 10 ticks at most. More Overclocker Upgrades make each hit stronger. A maximum of 4 have an effect.
- A redstone signal switches the array off.
- The crystals need 2 blocks of free space above the array. With less space they stay lower or fire from the deck.

> **WARNING:** The machine explodes on overvoltage above HV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_sky_patrol_laser_tower" fallbackText="-" />
