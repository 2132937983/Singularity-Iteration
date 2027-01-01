---
navigation:
  title: "Rail Gun Turret"
  icon: mio_icif:producer/block_laser_defense_tower
  parent: machines.md
  position: 38
item_ids:
  - mio_icif:producer/block_laser_defense_tower
---

# Rail Gun Turret

<Row>
  <BlockImage id="mio_icif:producer/block_laser_defense_tower" scale="3" />
</Row>

## Function

The Rail Gun Turret is a closed block while no target is near. It opens when it finds a target, and fires 10 ticks later.
A current in the two rails pushes a pulse of plasma out of the muzzle. The turret makes the plasma from air, so it uses no ammunition.
One volley hits up to 5 targets in line of sight, one after another. Each hit costs EU.
The default scan box reaches 16 blocks in each direction. The GUI extends the box up to 32 blocks.
Blacklist mode attacks hostile mobs except listed ones. Whitelist mode attacks only listed mobs, tags and players.

## Technical data

<SiSpecs id="mio_icif:producer/block_laser_defense_tower" />

## Procedure

1. Place the turret at a position with a clear view of the area.
2. Connect an MV cable to the machine.
3. Open the GUI and set the horizontal and vertical range.
4. Select the targeting mode and add entries to the list.

## Notes

- The upgrade bay accepts Overclocker, Transformer, Energy Storage and Redstone Signal Inverter Upgrades.
- An Overclocker Upgrade increases the damage per second to one target by about 43%. Each hit then costs 50% more EU.
- The turret hits the same target every 10 ticks at most. More Overclocker Upgrades make each hit stronger. A maximum of 4 have an effect.
- A redstone signal switches the turret off.

> **WARNING:** The machine explodes on overvoltage above MV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_laser_defense_tower" fallbackText="-" />
