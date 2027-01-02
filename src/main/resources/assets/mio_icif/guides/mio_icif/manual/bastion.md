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
  - mio_icif:bastion/walk_open
  - mio_icif:bastion/walk_turn
  - mio_icif:bastion/corner_base
  - mio_icif:bastion/corner_mid
  - mio_icif:bastion/corner_lit
  - mio_icif:bastion/col_base
  - mio_icif:bastion/col_mid
  - mio_icif:bastion/col_lit
  - mio_icif:bastion/dais
  - mio_icif:bastion/spot
  - mio_icif:bastion/cradle
  - mio_icif:bastion/dock
  - mio_icif:bastion/gear_wall
  - mio_icif:bastion/magazine
  - mio_icif:bastion/door
  - mio_icif:bastion/gate
  - mio_icif:bastion/sky
  - mio_icif:bastion/landing
---

# Bastion Parts

These parts build halls, shafts and galleries around your machines.
The parts use no EU. Only the Suit Bay and the Gear Wall store gear.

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
  <ItemImage id="mio_icif:bastion/walk_open" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_turn" scale="2" />
  <ItemImage id="mio_icif:bastion/parapet" scale="2" />
  <ItemImage id="mio_icif:bastion/dais" scale="2" />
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

## The Suit Bay

<Row>
  <ItemImage id="mio_icif:bastion/cradle" scale="3" />
</Row>

A Suit Bay holds four pieces of armor and two items for the hands. Stand in front of it, and it puts the armor on you piece by piece.

<RecipesFor id="mio_icif:bastion/cradle" />

- Use it with armor, a weapon or a tool: the item goes into the bay. You get the old item back.
- Use it with an empty hand: you put the suit on. Use it again to stop. The pieces that you do not wear yet go back into the bay.
- Use an empty bay with an empty hand: your gear goes into the bay.
- Use it with an Armory Remote: the bay shows a suit of that Armory. Use it again for the next suit. Sneak to stop this.

The gear of the bay itself costs no EU. A suit of an Armory uses the EU of that Armory when you put it on.

You can walk while you put a suit on. If you go more than 6 blocks away, the pieces that you do not wear yet go back into the bay.
If you call the suit from far away with the remote, it flies to you.

You do not have to link a bay that is less than 48 blocks away from your Armory:

- An empty bay takes a suit that has no place yet.
- It stops doing this when you put gear into it, or unlink it with the remote.

## The Wingman Dock

<Row>
  <ItemImage id="mio_icif:bastion/dock" scale="3" />
</Row>

A Wingman Dock is a bay that hangs on a wall. Point at a wall to place it, as high as you like.

<RecipesFor id="mio_icif:bastion/dock" />

It works like a Suit Bay. By itself it takes one of the last suits of the Armory. You can see where its Wingman is:

- The jaws hold his boots and the yoke holds his back: he is at home.
- The jaws are open: he is on his way home.
- All is put away: he is out, or no suit belongs here.

When he leaves, the jaws let go first. He steps out and then climbs.
When he comes home, he backs in. A Wingman does the same in a Suit Bay.

## The Suit Magazine

<Row>
  <ItemImage id="mio_icif:bastion/magazine" scale="3" />
</Row>

A Suit Magazine shows the six suits of an Armory on one drum. It stores nothing: the gear stays in the Armory.

<RecipesFor id="mio_icif:bastion/magazine" />

Put it less than 48 blocks away from your Armory. It links to the Armory by itself.

- Use the suit at the front: you put it on. Use it again to stop.
- Use a different suit: the drum turns that suit to the front.
- Use the empty place at the front: your suit goes back into the Armory.

When you come back in a suit of this Armory, the drum turns the place of that suit to the front.
When nobody is near, the drum turns the suit that needs the most service to the front. Service is faster there.
Each suit uses the EU of the Armory when you put it on.
A suit on a rack of a hangar stays there. The drum shows it only when it is at the front.

## The Gear Wall

<Row>
  <ItemImage id="mio_icif:bastion/gear_wall" scale="3" />
</Row>

A Gear Wall has three places for weapons and tools. It stands in line with other walls. Its shutters open when you come near.

<RecipesFor id="mio_icif:bastion/gear_wall" />

- Point at a place with an empty hand: the item comes to your hand in about one second.
- Point at an empty place with a weapon or a tool: the item goes there.
- Point at a full place with a weapon or a tool: the two items change places.

The item stays in the wall until your hand has it. If you go more than 6 blocks away, the item goes back to its place.
In a fight the wall gives you the item in half a second.
Only the owner can take items or put items in.

An empty place remembers the item that you took.

- Point at that place with an empty hand: the item goes back from your inventory.
- Put a different item there: the place forgets the first item.

An Armory of yours less than 48 blocks away takes care of the wall:

- It charges and repairs the items in the wall. If there is not enough power for all, the suits come first, but the walls always get a quarter.
- Sneak and use a place with an empty hand: the item goes along with a suit.

### Items that go along with a suit

That suit is the one that you wear. If you wear none, it is the suit that the Armory charges first.

- A suit takes up to four items along. One item can go along with several suits.
- When you call that suit, the items come with it. They arrive when the suit closes.
- The first item comes to your hand. The others go to free places in your inventory. Nothing is pushed away.
- When you send the suit home, the items go back to their places. The next time, they come to the same place in your hotbar.
- When you change to another suit, the items of the last suit go home.
- A suit never waits for an item. If one is missing, the message tells you which one and why.

A place without a suit can take items along too. This makes a set of tools. In the Armory, set the empty place to be charged first. Then point at the items.

What comes when the item is not in a wall? Sneak and use it again to change the rule:

- A plain item: first "a plain one of the same type", then "a plain one for the same work", then "only this one", then it stays here.
- An enchanted item: first "only this one", then "one that is enchanted as well", then it stays here.
- An item with a name or other changes: only this one, then it stays here.

The Armory never uses an item with an enchantment, a name, modules or other changes in place of another one without asking.
If such an item could help, the message tells you its name. Sneak and use that item once to allow it. Do this again to stop it.

## Doors and gates

<Row>
  <ItemImage id="mio_icif:bastion/door" scale="3" />
  <ItemImage id="mio_icif:bastion/gate" scale="3" />
</Row>

A Door is as wide as one wall. A Main Gate is as wide as two walls and two times as high. They stand in line with the walls.

<RecipesFor id="mio_icif:bastion/door" />

<RecipesFor id="mio_icif:bastion/gate" />

- Walk to the door: it opens. It closes behind you. It stays closed when you only walk past it.
- Use it: it stays open. Use it again: it works by itself again.
- Give it a redstone signal: it stays open.
- Sneak and use it with an empty hand: it opens only for you and your team. Do this again to stop it.

You can go through when the door is half open. It does not close on a player, a Wingman or an animal.

## The roof that opens

<Row>
  <ItemImage id="mio_icif:bastion/sky" scale="3" />
</Row>

A Sky Gate is a strip of roof, 4 blocks wide and 12 blocks long. The opening in the middle is 8 blocks long.
Put strips side by side: they open together, from the middle to the two ends.

<RecipesFor id="mio_icif:bastion/sky" />

- Use it to open it or to close it.
- Give it a redstone signal: it stays open.

Rain and daylight come in when it is open.

When you or a member of your team flies to it, it opens by itself and closes again after that. It does the same for a Wingman and for a suit that you called.

## The lift

<Row>
  <ItemImage id="mio_icif:bastion/landing" scale="3" />
</Row>

Put one Lift Landing into each floor, one above the other. Together they are a lift with one deck.
Put an Open Gallery where the lift stops beside a gallery: its rail has a way through.
The opening is 6 blocks wide. Keep the space between the floors empty.

<RecipesFor id="mio_icif:bastion/landing" />

- Stand on the deck and jump: you go up one floor.
- Stand on the deck and sneak: you go down one floor.
- Use a landing without the deck: the deck comes to you.
- Use the landing where the deck is: the deck goes to the next floor. From the top floor it goes to the bottom floor.
- Give a landing a redstone signal: the deck comes to that landing.

Each landing has a cover, so you cannot fall into the shaft. The deck does not move when something is in the way.

## The lattice view

In the [lattice view](lattice.md) you see what is yours in a base. Hold the command wheel key (X), open the Gear page and select it. Your suits, gear, gates and Wingmen keep their colours, also behind walls.

Look at one of them and use it. The label tells you what will happen.

- A suit: it flies to you and you wear it. This needs a linked remote.
- A suit, with sneak: the Armory charges and repairs it first. Do this again to stop it.
- A Wingman: it flies home.
- A weapon or a tool in a Gear Wall: it flies to your hand.
- A place that waits for its item: the item goes back from your inventory.
- A weapon or a tool, with sneak: it goes along with your suit, or the rule changes. The label tells you what the next use does.
- A door, a gate or a Sky Gate: it opens, as when you stand before it.

A line goes from each suit to its Armory. A cross moves along the line while the Armory charges or repairs the suit.
The line below a suit shows its charge.

When something moves, the view draws where it will be. A full line is where it is now. A dashed line is where it will stop. The label tells you how many seconds are left.

- Doors, gates and Sky Gates: where the leaves will stop.
- The lift: the floor it goes to.
- The magazine: the suit that turns to the front.
- Pieces of a suit in the air: the rest of their way, and how many there are.
- A Wingman on his way home: his route and the bay he goes to.

Keep looking at a door, a Sky Gate or a bay, and the floor shows the room it needs.
The label of the Armory shows the power that comes in, how many items it services and how long this takes.

## Four buildings that are ready

The [Blueprint Builder](machines/producer_block_blueprint_builder.md) can build one for you.

1. Click "Catalog" in the Blueprint Builder.
2. Select a building: the Bastion Room (small), the Bastion Hall (medium), the Bastion Chamber (large) or the Bastion Arsenal (flagship).
3. Set its position. Put the materials into an Armory Material Interface and start.

In the materials a wall is one item. The drones set down all of it at once.
There is no Armory in these buildings. Put your own near them: bays, docks, the Suit Magazine and the Gear Walls link to it.

<GameScene zoom="2" interactive={true}>
  <SiStructure id="mio_icif:bastion_room" />
</GameScene>

<SiStructureInfo id="mio_icif:bastion_room" />

<GameScene zoom="1.2" interactive={true}>
  <SiStructure id="mio_icif:bastion_hall" />
</GameScene>

<SiStructureInfo id="mio_icif:bastion_hall" />

The Bastion Chamber and the Bastion Arsenal are 32 blocks across. You can turn them and look at them in the Catalog, and in JEI under "Multiblock Structures".

The Bastion Arsenal has these places:

- The hall: six bays below, four docks above, and a roof that opens over the middle.
- The control room: behind the hall. You enter it from the gallery and see the whole hall through its window. The Armory goes on its light floor.
- The plant room: below the control room, for machines that make or store energy.
- The lock: in front of the hall, with a main gate to the outside.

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

The lamps follow what happens:

- Nobody is there: the lamps are dim.
- Somebody comes near, or a Wingman: the lamps near him come on. They go dim some time after he leaves.
- A suit is charged, repaired, expected home or put on: the lamps there are at their brightest.

You only see this. The light level of the blocks stays the same, so no monsters spawn.
To keep the lamps on, turn off "Bastion lamps respond" in the settings.
