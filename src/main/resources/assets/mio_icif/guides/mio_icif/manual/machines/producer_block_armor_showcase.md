---
navigation:
  title: "Armor Showcase"
  icon: mio_icif:producer/block_armor_showcase
  parent: machines.md
  position: 8
item_ids:
  - mio_icif:producer/block_armor_showcase
---

# Armor Showcase

<Row>
  <BlockImage id="mio_icif:producer/block_armor_showcase" scale="3" />
</Row>

## Function

The Armor Showcase displays a full suit on a mannequin.
With an Armory Remote, the Equipment Console can exchange your worn suit with the showcase outfit.

A showcase puts one suit on show in a room of its own. To store and service whole sets of suits, use the [Armory](producer_block_armory.md) and the [Armory Hangar](producer_block_armory_hangar.md).

## Technical data

This block uses no EU.

## Procedure

1. Right-click the showcase with an armor piece or a weapon to put the item on the mannequin.
2. Sneak and right-click the showcase with an empty hand to swap your whole outfit.
3. Right-click the showcase with an empty hand to turn the mannequin.
4. Right-click the showcase with a paired Armory Remote to mirror a suit of the Armory.
5. Apply a redstone signal to the showcase to spin the turntable.
6. Right-click a side of the base plate with an empty hand to switch between the hologram and the physical display (the top of the plate still turns the mannequin).

## Notes

- A showcase that mirrors an Armory suit holds no items. Sneak and use the remote on the showcase to unlink the showcase.
- The console exchange works only with showcases near you or near the Armory.
- The outfit is shown as a hologram: see-through cyan light with a hologram grid, a scan band rising through it and short glitches now and then. When the outfit changes, the new one builds up from the feet along a scan line.
- Physical display: the real gear stands on the graphite mannequin in the light of the world, held by a mechanical cradle (a mast behind the figure, clamp arms to the shoulders and the hips) that unfolds when you switch; a nano or quantum suit keeps its breathing glow. Each projector keeps its own mode.
- Since 0.1.11.292 the showcase is a two-block glass display pod (it needs a free block above it; a showcase from an older save grows its glass when it loads and the block above is free, and stays one block high when something is in the way): the figure stands on the turntable at 0.64 size and turns to you when you are within 3 blocks; light strips on the four posts, the base and the top cap take the colour of the suit (ice blue for quantum, green for nano, cyan for anything else), and 10 lights on the front of the base show the average charge of the shown pieces; an empty pod shows a faint, flickering outline of the mannequin. A use on the glass works like a use on the base, and breaking the glass breaks the whole pod. To switch the display mode, use a side of the base. Linking with the remote needs the Armory within 16 blocks in the same dimension: the pod becomes the launch pod of that suit, and when you summon the suit the pieces fly out of the iris in the top cap. Each suit has one launch pod: when another pod takes the suit the old one unlinks itself; picking another suit, unlinking or breaking the pod gives the suit back to the Armory. A far Armory linked before still shows its suit, but the pod is not its launch pod.
- Nobody else can change the link of a showcase that has an owner, and the remote links only to an Armory of your own.
- A suit is in one place only: once a display pod launches it, it no longer stands in the Armory Hangar and does not get the faster service there.

## Recipe

<RecipesFor id="mio_icif:producer/block_armor_showcase" fallbackText="-" />
