---
navigation:
  title: "Armory Hangar"
  icon: mio_icif:producer/block_armory_hangar
  parent: machines.md
  position: 9
item_ids:
  - mio_icif:producer/block_armory_hangar
  - mio_icif:producer/block_armory_hangar_deck
  - mio_icif:producer/block_armory_hangar_post
  - mio_icif:producer/block_armory_hangar_bay
---

# Armory Hangar

<GameScene zoom="2.5" interactive={true}>
  <SiStructure id="mio_icif:armory_hangar_hall" />
</GameScene>

<SiStructureInfo id="mio_icif:armory_hangar_hall" />

## Function

The Armory Hangar is the home of the six suits of an Armory. Six bays stand round a launch pad, and each suit stands in its own bay at full size. Suits in the hangar are repaired and charged 8 times faster and fly out of their own bay when you call them. Wingmen leave from here and come back here.

The hangar stores nothing: the gear stays in the Armory. When you take the hangar down, nothing is lost.

There are two sizes, made of the same blocks:

| | Full size | Small |
|---|---|---|
| Size | 9 x 6 blocks, 6 high; you can walk in | 3 x 3 x 3 blocks |
| Suits | full size, in bays | 0.55 size, on racks |
| Service | 8 times faster for each suit with a bay | 8 times faster for all six |
| Bays | 0 to 6; you can add them later | not needed |

A small hangar from an older world works as before and does not grow by itself.

## Technical data

The hangar takes no power of its own: the Armory pays for the service and the launches. In the hangar, a suit may use up to 8 times the Armory's maintenance budget (4 times its input) in one tick, from the Armory's buffer.

## Building the full-size hangar

1. Place the Armory Hangar Pad. Its front faces you; the hangar stands behind it and is open on your side.
2. Lay 38 Armory Hangar Decks in the shape of half an octagon.
3. Set 44 Armory Hangar Posts: seven ribs, and the ring on top. A post becomes the part that belongs to its place, so you do not have to turn it.
4. Right-click the pad with an Armory Remote linked to an Armory: the hangar links when the Armory is yours and within 16 blocks in the same dimension.
5. Place Armory Hangar Bays between the ribs. A bay is one item, three blocks high, and its place decides its number.

Right-click the pad with an empty hand to see its state: how many decks and posts are missing, how many spots are blocked, and where the next part goes.

- Keep the 3 x 3 shaft above the pad clear, from the floor up through the ring. Torches and carpets do not block it.
- With 4 more clear blocks above the ring, Wingmen go straight up and down through it. Under a roof they use the open front. When the front is blocked too, they start and land at the pad.
- To rebuild a small hangar, first remove the 8 posts on its corners (they stand in the shaft). The decks can stay.

## Using a bay

- **Right-click:** put this suit on. It costs as much as a summon. With a block in your hand nothing happens, so you can build here.
- **Right-click an empty bay:** the armour you wear and the weapons in your hands go in. This costs half as much.
- **Sneak and right-click:** open the Armory screen at this suit.

## Reading the hangar

Each bay has a phase head on the left and one on the right, on rails. Their height is the state, so you can read it with all effects off:

| Phase heads | Meaning |
|---|---|
| level at the chest | ready |
| low | empty bay |
| sinking slowly to the floor | the Armory has no power |
| rising together | charging; the height is the charge, the top is full |
| once from the feet to the head | just came in, being checked |
| moving at different heights | under repair |
| standing at different heights | no power or no mana for the repair |
| at the top | the suit is out, or on its way in or out |

Each kind of suit is repaired in its own way: electric armour piece by piece; a Nano suit by weaving from both sides; a Quantum suit from scattered to aligned; and a Quantum suit with a Graviton Bulwark or Advanced Propulsion core by closing to one line at the chest.

## Notes

- One hangar per Armory: linking another hangar unlinks the first one within a second. Sneak and use the remote on the pad to unlink it; breaking the pad unlinks it too.
- A suit in a display pod stays in its pod: it launches from the pod, gets no boost, and does not appear in the hangar as well.
- A suit without a bay stays in the care of the Armory: you can wear it and send it out, without the faster service.
- When several Wingmen leave together, they go one after another from the middle outwards. An urgent call does not wait: when you are far from the hangar, the pieces take the direct way.

## The small hangar

<GameScene zoom="4" interactive={true}>
  <SiStructure id="mio_icif:armory_hangar" />
</GameScene>

<SiStructureInfo id="mio_icif:armory_hangar" />

1. Place the pad and put a deck on each of the 8 blocks round it (on the same level).
2. Stack two posts on each corner deck.
3. Keep the cross above the pad clear (the middle of each side, two blocks high): the racks stand there.
4. Link it with the remote, as the full-size one.

Rack lights: cyan for a stored suit, green while it is repaired or charged, amber while it is out as a Wingman, dark for an empty rack.

## Recipe

<RecipesFor id="mio_icif:producer/block_armory_hangar" fallbackText="-" />
<RecipesFor id="mio_icif:producer/block_armory_hangar_deck" fallbackText="-" />
<RecipesFor id="mio_icif:producer/block_armory_hangar_post" fallbackText="-" />
<RecipesFor id="mio_icif:producer/block_armory_hangar_bay" fallbackText="-" />
