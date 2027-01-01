// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armament.Actor;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.armament.Issue;
import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.12 (FORGE): which items are drawn as the new equipment, and from what: {@code armament/<name>.arms} and {@code armament/<name>.png}. The things in {@link Issue} and
 * the three suits; everything else is as it was. Without the setting, or when a pack breaks a file, the older model of that item is drawn in the older way.
 */
public final class Arms {
    private Arms() {}

    /** A suit, and the colour of its light. */
    public enum Suit {
        NANO("suit_nano", 0x62EE74), QUANTUM("suit_quantum", 0x45CDF2), ECLIPSE("suit_eclipse", 0xE6EDFF);

        public final String file;
        public final int colour;

        Suit(String file, int colour) { this.file = file; this.colour = colour; }
    }

    /** A thing in the hand. {@code older}: from its own pixels into the space of the older things in the hand (-z ahead, the grip at the origin); {@code lo}, {@code hi}: its box there. */
    public record Thing(String name, ArmsModel model, String hold, ResourceLocation skin, Matrix4f older, float[] lo, float[] hi) {
        public boolean strikes() { return hold.equals("saber") || hold.equals("sword"); }
    }

    private static final Map<String, Optional<ArmsModel>> MODELS = ClientState.perReload(new HashMap<>());
    private static final Map<Item, Optional<Thing>> ITEMS = ClientState.perReload(new IdentityHashMap<>());

    public static boolean wanted() { return FcsClientConfig.forgedArms(); }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path); }

    static ResourceLocation skin(String name) { return id("armament/" + name + ".png"); }

    @Nullable
    static ArmsModel model(String name) {
        return MODELS.computeIfAbsent(name, n -> {
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(id("armament/" + n + ".arms"))) {
                return Optional.of(ArmsModel.read(new BufferedInputStream(in)));
            } catch (Exception e) {
                Singularity_Iteration.LOGGER.error("Equipment {} cannot be read; its older model is used", n, e);
                return Optional.empty();
            }
        }).orElse(null);
    }

    /** What {@code stack} is in a hand; null: nothing of ours. */
    @Nullable
    public static Thing thing(ItemStack stack) {
        if (stack.isEmpty() || !wanted() || !FcsClientConfig.handheldModels()) return null;
        return ITEMS.computeIfAbsent(stack.getItem(), Arms::make).orElse(null);
    }

    private static Optional<Thing> make(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        Issue what = Singularity_Iteration.MOD_ID.equals(id.getNamespace()) ? Issue.of(id.getPath()) : null;
        ArmsModel m = what == null ? null : model(what.file());
        if (m == null) return Optional.empty();
        Matrix4f older = older(m, what.hold()), at = new Matrix4f();
        Matrix4f[] parts = new Matrix4f[m.parts.size()];
        m.pose(new float[Gear.COUNT], parts);
        Vector3f lo = new Vector3f(1e9F), hi = new Vector3f(-1e9F), v = new Vector3f();
        for (ArmsModel.Part p : m.parts) {
            older.mul(parts[p.index], at);
            if (Math.abs(at.determinant3x3()) < 1e-4F) continue;
            for (float[] f : p.faces) for (int i = 0; i < 20; i += 5) {
                at.transformPosition(v.set(f[i], f[i + 1], f[i + 2]));
                lo.min(v);
                hi.max(v);
            }
        }
        return Optional.of(new Thing(what.file(), m, what.hold(), skin(what.file()), older, new float[]{lo.x, lo.y, lo.z}, new float[]{hi.x, hi.y, hi.z}));
    }

    /** As it is held: it points ahead, and the palm is at the origin. */
    static Matrix4f older(ArmsModel m, String hold) {
        Actor a = new Actor();
        a.take(m, hold, 1);
        ArmsModel.Socket grip = m.sockets.get("grip_r");
        Vector3f g = grip == null ? new Vector3f() : grip.at();
        return new Matrix4f().scaling(-1, 1, -1).rotate(a.in.mount).translate(-g.x, -g.y, -g.z);
    }

    // ---------------------------------------------------------------- the suits
    /** The suit that the pieces of a file {@code armor_models/<name>.json} belong to; null: none of the three. */
    @Nullable
    public static Suit suit(String name, boolean eclipse) {
        if (!wanted()) return null;
        Suit s = switch (name) {
            case "nano_helmet", "nano_chestplate", "nano_leggings", "nano_boots" -> Suit.NANO;
            case "quantum_helmet", "quantum_chestplate", "quantum_leggings", "quantum_boots" -> eclipse ? Suit.ECLIPSE : Suit.QUANTUM;
            default -> null;
        };
        return s == null || model(s.file) == null ? null : s;
    }

    private static final Map<Item, Optional<Wear>> WEARS = ClientState.perReload(new IdentityHashMap<>());

    /** What {@code stack} is on a body, when it is not of the three suits; null: nothing of ours. */
    @Nullable
    public static Wear wear(ItemStack stack) {
        if (stack.isEmpty() || !wanted()) return null;
        return WEARS.computeIfAbsent(stack.getItem(), item -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            Wear w = Singularity_Iteration.MOD_ID.equals(id.getNamespace()) ? Wear.of(id.getPath()) : null;
            return w == null || model(w.file) == null ? Optional.empty() : Optional.of(w);
        }).orElse(null);
    }

    /** Which piece of a suit a component comes with. */
    static EquipmentSlot slot(ArmsModel.Part p) {
        if (p.bone.startsWith("shin")) return p.name.startsWith("knee") || p.name.startsWith("lining") ? EquipmentSlot.LEGS : EquipmentSlot.FEET;
        if (p.bone.startsWith("thigh") || p.bone.startsWith("hip") || p.bone.equals("pelvis")) return EquipmentSlot.LEGS;
        return p.bone.startsWith("foot") ? EquipmentSlot.FEET : p.bone.equals("head") ? EquipmentSlot.HEAD : EquipmentSlot.CHEST;
    }

    // ---------------------------------------------------------------- lamps in another colour
    private static final Map<String, ResourceLocation> GREY = ClientState.perReload(new HashMap<>(), id -> Minecraft.getInstance().getTextureManager().release(id));

    /** The picture of {@code name} without its colours, each at its brightest: what lights up in another colour is drawn with it. */
    static ResourceLocation grey(String name) {
        return GREY.computeIfAbsent(name, n -> {
            ResourceLocation out = id("armament/grey/" + n);
            NativeImage image;
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(skin(n))) {
                image = NativeImage.read(in);
            } catch (Exception e) {
                image = new NativeImage(1, 1, false);
                image.setPixelRGBA(0, 0, -1);
            }
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                int c = image.getPixelRGBA(x, y), v = Math.max(c & 255, Math.max(c >> 8 & 255, c >> 16 & 255));
                image.setPixelRGBA(x, y, c & 0xFF000000 | v << 16 | v << 8 | v);
            }
            Minecraft.getInstance().getTextureManager().register(out, new DynamicTexture(image));
            return out;
        });
    }
}
