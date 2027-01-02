---
navigation:
  title: "Base Blocks"
  icon: mio_icif:bastion/hull_light
  parent: index.md
  position: 18
item_ids:
  - mio_icif:bastion/hull_light
  - mio_icif:bastion/hull_dark
  - mio_icif:bastion/deck_light
  - mio_icif:bastion/pane
  - mio_icif:bastion/light
  - mio_icif:bastion/drive
  - mio_icif:bastion/bay
  - mio_icif:bastion/rack
  - mio_icif:bastion/units
---

# Base Blocks

Ten plain blocks make a base. Each of them is a whole cube.
What you put together decides what it does: a wall, a door, a hatch, a lift or a hidden room.

<Row>
  <ItemImage id="mio_icif:bastion/hull_light" scale="2" />
  <ItemImage id="mio_icif:bastion/hull_dark" scale="2" />
  <ItemImage id="mio_icif:bastion/deck_light" scale="2" />
  <ItemImage id="mio_icif:bastion/pane" scale="2" />
  <ItemImage id="mio_icif:bastion/light" scale="2" />
</Row>

<Row>
  <ItemImage id="mio_icif:bastion/drive" scale="2" />
  <ItemImage id="mio_icif:bastion/bay" scale="2" />
  <ItemImage id="mio_icif:bastion/rack" scale="2" />
  <ItemImage id="mio_icif:bastion/units" scale="2" />
</Row>

## The blocks

| Block | What it is for |
|---|---|
| <ItemLink id="mio_icif:bastion/hull_light" /> | The white wall. It can move. |
| <ItemLink id="mio_icif:bastion/hull_dark" /> | The dark frame. It never moves. |
| <ItemLink id="mio_icif:bastion/deck_light" /> | The floor. It can move too. |
| <ItemLink id="mio_icif:bastion/drive" /> | Opens the shell or the floor in front of it. |
| <ItemLink id="mio_icif:bastion/bay" /> | Holds a suit, or a Wingman. |
| <ItemLink id="mio_icif:bastion/rack" /> | Holds one weapon or tool behind a wall. |
| <ItemLink id="mio_icif:bastion/light" /> | A lamp that wakes when somebody comes. |
| <ItemLink id="mio_icif:bastion/pane" /> | Glass. Panes side by side look like one pane. |
| <ItemLink id="mio_icif:bastion/units" /> | A block of small units, for walls and columns. |

The tenth block is the [Armory](machines/producer_block_armory.md). No block here uses EU.

Seams and edges come by themselves. They show where the blocks belong together.

## To get them

1. Craft White Shell from iron plates and stone: one craft gives 16.
2. Put White Shell into a stonecutter to change it into Graphite Frame or Base Deck.
3. Craft the other blocks from shell.

<RecipesFor id="mio_icif:bastion/hull_light" />

<RecipesFor id="mio_icif:bastion/light" />

<RecipesFor id="mio_icif:bastion/pane" />

<RecipesFor id="mio_icif:bastion/units" />

## A door

One rule is enough: white moves, dark does not, and a drive opens the white part that the dark frame holds.

1. Build a wall from White Shell.
2. Change the blocks round the door into Graphite Frame, all the way round.
3. Replace one block of that frame with a Drive that looks at the door.

The door is as large as its frame: from 1×2 to 16×16. The plates sink into the wall and slide behind the blocks beside it. Leave some wall on both sides for them.
A frame can have more than one drive, and the door is still one door. When you remove a drive, another one works the door.

- Walk to the door: it opens. It closes behind you. It stays closed when you only walk past it.
- Use the door or the drive: it stays open. Use it again: it works by itself again.
- Give the drive a redstone signal: it stays open.
- Sneak and use it with an empty hand: it opens only for you and your team. Do this again to stop it.

It does not close on a player, a Wingman or an animal. Without its drive a door is a plain wall again.

<RecipesFor id="mio_icif:bastion/drive" />

## A door that nobody sees

Put a Drive behind a plain white wall, three blocks or more above the floor. It must look at the wall.
Now the wall below it opens, three blocks wide. While it is shut, you only see some more plain seams in the wall.

Put drives side by side to make it wider. Drives with one block between them still make one door. Only the owner sees its label before it opens.

<GameScene zoom="2.5" interactive={true}>
  <SiStructure id="mio_icif:arsenal_cell" />
</GameScene>

<SiStructureInfo id="mio_icif:arsenal_cell" />

## Hatches and lifts

The same rule works in a floor and in a roof. Frame a part of the Base Deck or of a white ceiling, and put a Drive into the frame.

- A hatch opens when you use it, or with a redstone signal. A roof also opens for who flies to it.
- Two hatches of the same size, one above the other, are a lift. Leave the space between the floors empty.

On the lift:

- Jump to go up. Sneak to go down.
- Use the hatch of a floor to call the deck.
- A redstone signal calls the deck too.
- The deck does not take other players to a floor that opens only for you.

A large deck waits for the hatch above it to open before it leaves. If you remove the floor it goes to, it comes back.

## The Service Bay

One block is one bay.

- In a floor it holds a suit. It needs two free blocks above it.
- In a wall it holds a Wingman. It needs free space in front of it.

The block needs no arms. Small units come out of it, take the suit and work on it. First they scan what came home. Then they charge and repair what needs it. When there is nothing to do, they go back into the block.

- Use it with armor, a weapon or a tool: the item goes into the bay. You get the old item back.
- Use it with an empty hand: you put the suit on. Use it again to stop.
- Use an empty bay with an empty hand: your gear goes into the bay.
- Use it with an Armory Remote: the bay shows a suit of that Armory. Use it again for the next suit. Sneak to stop this.

Less than 48 blocks away from your Armory, the bay links by itself. An empty bay takes a suit that has no place yet. It stops doing this when you put gear into it, or unlink it with the remote.

The gear of the bay itself costs no EU. A suit of an Armory uses the EU of that Armory when you put it on.

<RecipesFor id="mio_icif:bastion/bay" />

## The Gear Rack

One block holds one weapon or tool. Racks side by side are one wall and share their length, up to eight blocks. A long rifle needs free places beside it.

The wall opens when you walk to it or look at it from near. It stays closed when you walk past.

- Point at a rack with an empty hand: the item comes to your hand in about one second. In a fight it takes half a second.
- Point at an empty rack with a weapon or a tool: the item goes there.
- Point at a full rack with a weapon or a tool: the two items change places.

The item stays in the rack until your hand has it. If you go more than 6 blocks away, the item goes back to its place. Only the owner can take items or put items in.

An empty rack remembers the item that you took. Point at it with an empty hand, and the item goes back from your inventory.

An Armory of yours less than 48 blocks away charges and repairs the items. If there is not enough power for all, the suits come first, but the racks always get a quarter.

<RecipesFor id="mio_icif:bastion/rack" />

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

## The base answers

Call a suit or send a Wingman out. The base gets ready from where you stand: lamps, the doors of the hall, and the racks within reach. This takes about one second, and nothing waits for it.

In a fight all of it opens at the same time. After the last item arrives, the base closes again by itself.

## See it before you place it

Hold one of these blocks and point at a place:

- A full line: this will open.
- A dashed line: the plates go there.
- Small cubes: a block is missing here. The label tells you how many.
- Red: this block stops a door, or something is in the way.

The drive itself uses the same rule, so what you see is what you get. Turn the lattice display off in the settings to hide this.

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
- Pieces of a suit in the air: the rest of their way, and how many there are.
- A Wingman on his way home: his route and the bay he goes to.

Keep looking at a door, a Sky Gate or a bay, and the floor shows the room it needs.
The label of the Armory shows the power that comes in, how many items it services and how long this takes.

## Ten buildings that are ready

The [Blueprint Builder](machines/producer_block_blueprint_builder.md) can build one for you. Click "Catalog", select a building, set its position and start.

| Building | Size | What is in it |
|---|---|---|
| Hidden Cell | 9×6×4 | One suit, one wall of racks, behind a plain wall. |
| Fitting Room | 12×7×13 | One bay and eight racks. |
| Fitting Hall | 25×8×18 | Six suits and two walls of racks. |
| The Breech | 29×20×26 | Three suits, fourteen docks and a roof that opens. |
| Armed Base | 25×14×29 | Everything in one building. |
| Deployment Well | 21×17×19 | Under the ground. A lift goes up to a hatch in the grass. |
| Gear Stack | 17×20×17 | Racks on all floors. |
| Wingman Hangar | 23×15×26 | Forty-eight docks in the walls, two bays in the floor. |
| Command Centre | 19×7×22 | Windows on all sides, one bay and eight racks. |
| Service Line | 31×8×11 | Seven bays in a line. |

There is no Armory in the Wingman Hangar and in the Service Line: put your own near them. All ten use the same blocks that you have. Change what you like.

<GameScene zoom="2" interactive={true}>
  <SiStructure id="mio_icif:arsenal_room" />
</GameScene>

<SiStructureInfo id="mio_icif:arsenal_room" />

<GameScene zoom="1.2" interactive={true}>
  <SiStructure id="mio_icif:arsenal_hall" />
</GameScene>

<SiStructureInfo id="mio_icif:arsenal_hall" />

## Light

Lit modules light the modules around them. Each wall shows where its lamps are.
Light enters a wall at the front only. It does not go through to the other side.

The lamps follow what happens:

- Nobody is there: the lamps are dim.
- Somebody comes near, or a Wingman: the lamps near him come on. They go dim some time after he leaves.
- A suit is charged, repaired, expected home or put on: the lamps there are at their brightest.

You only see this. The light level of the blocks stays the same, so no monsters spawn.
To keep the lamps on, turn off "Bastion lamps respond" in the settings.

## Older parts

Bases from before have larger parts: walls, gates and docks in one piece. They still work, and they keep what is in them. See [Older Base Parts](bastion_old.md).

A stonecutter changes them into the new blocks.
