---
navigation:
  title: "Bastion Parts"
  icon: mio_icif:bastion/wall_a
  parent: index.md
  position: 18
item_ids:
  - mio_icif:bastion/hull_light
  - mio_icif:bastion/hull_dark
  - mio_icif:bastion/deck_light
  - mio_icif:bastion/deck_dark
  - mio_icif:bastion/wall_a
  - mio_icif:bastion/wall_b
  - mio_icif:bastion/wall_c
  - mio_icif:bastion/wall_g
  - mio_icif:bastion/wall_r0
  - mio_icif:bastion/cells
  - mio_icif:bastion/window
  - mio_icif:bastion/parapet
  - mio_icif:bastion/beam
  - mio_icif:bastion/beam_lit
  - mio_icif:bastion/walk
  - mio_icif:bastion/walk_lit
  - mio_icif:bastion/walk_turn
  - mio_icif:bastion/corner_base
  - mio_icif:bastion/corner_mid
  - mio_icif:bastion/corner_lit
  - mio_icif:bastion/col_base
  - mio_icif:bastion/col_mid
  - mio_icif:bastion/col_lit
  - mio_icif:bastion/spot
---

# Bastion Parts

These parts build halls, shafts and galleries around your machines.
The parts are for building only: they use no EU and store nothing.

## Plain blocks

<Row>
  <ItemImage id="mio_icif:bastion/hull_light" scale="2" />
  <ItemImage id="mio_icif:bastion/hull_dark" scale="2" />
  <ItemImage id="mio_icif:bastion/deck_light" scale="2" />
  <ItemImage id="mio_icif:bastion/deck_dark" scale="2" />
</Row>

The pattern of a plain block continues from block to block across 4 blocks.

## Modules

<Row>
  <ItemImage id="mio_icif:bastion/wall_a" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_b" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_c" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_g" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_r0" scale="2" />
  <ItemImage id="mio_icif:bastion/cells" scale="2" />
  <ItemImage id="mio_icif:bastion/window" scale="2" />
</Row>

<Row>
  <ItemImage id="mio_icif:bastion/corner_base" scale="2" />
  <ItemImage id="mio_icif:bastion/corner_mid" scale="2" />
  <ItemImage id="mio_icif:bastion/corner_lit" scale="2" />
  <ItemImage id="mio_icif:bastion/beam" scale="2" />
  <ItemImage id="mio_icif:bastion/beam_lit" scale="2" />
</Row>

<Row>
  <ItemImage id="mio_icif:bastion/walk" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_lit" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_turn" scale="2" />
  <ItemImage id="mio_icif:bastion/parapet" scale="2" />
  <ItemImage id="mio_icif:bastion/spot" scale="2" />
</Row>

A module fills many blocks, but it is one item.
You place it with one click, and you break it with one click.

## To get them

You learn two recipes. A stonecutter makes all other parts.

1. Craft hull plates from iron plates and stone.
2. Craft Hangar Walls from hull plates.
3. Put a hull plate into a stonecutter to change it into another plain block.
4. Put a module into a stonecutter to change it into another module.

<RecipesFor id="mio_icif:bastion/hull_light" />

<RecipesFor id="mio_icif:bastion/wall_a" />

## To place a module

An outline shows the position before you click. White: the module fits. Red: a block or a player is in the way.

- On the ground, the module looks at you.
- Against a plain wall, the module looks away from that wall.
- At the end of a wall, the next wall continues in line.
- At the end of a wall, a corner column starts a corner of 45 degrees. Sneak to keep the line straight.
- On top of a wall, the next module stands in line with it.
- On the front of a wall, a gallery lines up with the wall at the height you point at.

## To build a hall with eight sides

You do not count blocks. The last wall meets the first wall.

1. Place a wall on the ground.
2. Point at its end and place a second wall.
3. Point at the end of the second wall and place a Corner Column.
4. Point at the far side of the column and place a wall.
5. Do steps 2 to 4 again until the last wall meets the first wall.
6. Put a second row of walls on top, then a ring beam.

## Light

Lit modules light the modules around them. Each wall shows where its lamps are.
Light enters a wall at the front only. It does not go through to the other side.
