---
navigation:
  title: "Armory Hangar"
  icon: siteration:producer/block_armory_hangar
  parent: machines.md
  position: 9
item_ids:
  - siteration:producer/block_armory_hangar
  - siteration:producer/block_armory_hangar_deck
  - siteration:producer/block_armory_hangar_post
---

# Armory Hangar

<GameScene zoom="4" interactive={true}>
  <SiStructure id="siteration:armory_hangar" />
</GameScene>

<SiStructureInfo id="siteration:armory_hangar" />

## Function

The Armory Hangar is a 3 x 3 x 3 multiblock beside the Armory: six racks stand round a launch pad, and each suit of the Armory hangs on its own rack. Suits on the racks are repaired and charged 8 times faster, launch from their rack, and Wingmen take off from and land on the pad. The hangar stores nothing: the suits stay in the Armory, and the hangar only shows them and gives them a place to start from.

## Power data

The hangar takes no power of its own: the Armory pays for the service and the launches. On a rack, a suit may use up to 8 times the Armory's maintenance budget (4 times its input) in one tick, from the Armory's buffer.

## Building

1. Place the Armory Hangar Pad; its front faces you, the racks stand behind it and on both sides.
2. Put an Armory Hangar Deck on each of the 8 blocks round the pad (on the same level).
3. Stack two Armory Hangar Posts on each corner deck.
4. Keep the cross above the pad clear (the middle of each side, two blocks high): the racks stand there. A torch or a carpet does not block it, a full block does.
5. Right-click the pad with an Armory Remote linked to an Armory: the hangar links when the Armory is within 16 blocks in the same dimension and you may use it.

Right-click the pad with an empty hand to see its state: missing parts and blocked spots, no link, or how many suits hang on the racks.

## Notes

- One hangar per Armory: linking another hangar unlinks the first one within a second. Sneak and use the remote on the pad to unlink it; breaking the pad unlinks it too.
- A suit in a display pod stays in its pod: it launches from the pod and gets no boost. All other suits hang on the racks, even empty ones.
- Rack lights: cyan for a stored suit, green while it is repaired or charged, amber while it is out as a Wingman, dark for an empty rack.
- The real gear hangs on the racks at 0.55 size in the light of the world; when you summon a suit, the pieces fly from its rack.
- Wingmen open the iris of the pad when they leave and come back to it to dock.

## Recipe

<RecipesFor id="siteration:producer/block_armory_hangar" fallbackText="-" />
<RecipesFor id="siteration:producer/block_armory_hangar_deck" fallbackText="-" />
<RecipesFor id="siteration:producer/block_armory_hangar_post" fallbackText="-" />
