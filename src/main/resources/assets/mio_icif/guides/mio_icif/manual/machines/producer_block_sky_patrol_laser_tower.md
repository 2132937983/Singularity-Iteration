---
navigation:
  title: "Sky Patrol Laser Defense Station"
  icon: mio_icif:producer/block_sky_patrol_laser_tower
  parent: machines.md
  position: 59
item_ids:
  - mio_icif:producer/block_sky_patrol_laser_tower
---

# Sky Patrol Laser Defense Station

<Row>
  <BlockImage id="mio_icif:producer/block_sky_patrol_laser_tower" scale="3" />
</Row>

## Function

The Sky Patrol Laser Defense Station fires laser beams at up to 10 targets in line of sight. Each hit costs EU.
The default scan box reaches 32 blocks in each direction. The GUI extends the box up to 64 blocks.
Blacklist mode attacks hostile mobs except listed ones. Whitelist mode attacks only listed mobs, tags and players.

## Technical data

<SiSpecs id="mio_icif:producer/block_sky_patrol_laser_tower" />

## Procedure

1. Place the tower at a position with a clear view of the area.
2. Connect an HV cable to the machine.
3. Open the GUI and set the horizontal and vertical range.
4. Select the targeting mode and add entries to the list.

## Notes

- The upgrade bay accepts Overclocker, Transformer, Energy Storage and Redstone Signal Inverter Upgrades.
- A redstone signal switches the tower off.

> **WARNING:** The machine explodes on overvoltage above HV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_sky_patrol_laser_tower" fallbackText="-" />
