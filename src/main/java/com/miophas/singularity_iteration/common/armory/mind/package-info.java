/**
 * The mind of the Wingman squad (0.1.11.445): what it knows, what it decides and how it flies.
 *
 * <p>No class here touches Minecraft. The game ({@code common.armory.WingmanSquad} and the parts of a Wingman), the unit tests
 * and the offline lab ({@code tools/wingman_lab}) run the same code. The layers, from slow to fast:
 * <ol>
 *   <li>{@link com.miophas.singularity_iteration.common.armory.mind.Picture}: what the squad has seen, and how sure it still is;</li>
 *   <li>{@link com.miophas.singularity_iteration.common.armory.mind.Nerve}: can the squad win here, and so how it carries itself;</li>
 *   <li>{@link com.miophas.singularity_iteration.common.armory.mind.Tactics}: the jobs of the moment, shared out over the squad;</li>
 *   <li>{@link com.miophas.singularity_iteration.common.armory.mind.Choice}: one Wingman's own decision, with inertia and memory;</li>
 *   <li>{@link com.miophas.singularity_iteration.common.armory.mind.FlightLaw}: the way of a body with mass to where it wants to be.</li>
 * </ol>
 * Design notes: {@code docs/design/wingman_mind.md}.
 */
package com.miophas.singularity_iteration.common.armory.mind;
