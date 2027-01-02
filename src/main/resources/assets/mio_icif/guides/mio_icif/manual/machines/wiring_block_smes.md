---
navigation:
  title: "Superconducting Coil Storage"
  icon: mio_icif:wiring/block_smes
  parent: power.md
  position: 30
item_ids:
  - mio_icif:wiring/block_smes
---

# Superconducting Coil Storage

<Row>
  <BlockImage id="mio_icif:wiring/block_smes" scale="3" />
</Row>

## Function

The coil store has the highest power of all single storage blocks. It sends 64 LuV packets a tick: 2,097,152 EU/t.
It holds 200,000,000 EU, half of an EESU.
Use it for a load that is very large for a short time. Three full coil stores start one fusion reactor.
The front face outputs EU. The other five faces receive EU.

## Technical data

<SiSpecs id="mio_icif:wiring/block_smes" />

## Procedure

1. Place the coil store with the front face toward the load.
2. Connect the front face with superconducting cable, or place it directly against a port that takes LuV.
3. Connect another face to the grid. It fills from the surplus.
4. Wait until it is full before you start the reactor.

## How the network uses it

- Every other source comes first. The coil store gives only what is still missing.
- It fills before the batteries do. On the same line it never charges a battery.
- You do not have to set anything.

## Science

A direct current runs in six coils of niobium-titanium. Cold enough, they have no resistance, so the current does not fade.
The energy is in the magnetic field: E = ½LI². It can leave as fast as the power electronics allow.
Such stores are real, but much smaller. The figures here are those of the game.

## Notes

- Coil stores next to each other join into one bank. Capacity and packets add up.
- The coil store does not lose energy while it stands by.

> **WARNING:** The output is LuV. Only superconducting cable carries it. A machine with a lower voltage tier explodes.

## Recipe

<RecipesFor id="mio_icif:wiring/block_smes" fallbackText="-" />
