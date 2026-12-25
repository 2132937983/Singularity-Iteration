package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the squad knows together. A sighting of one is a sighting of all, at the moment it is made; what nobody sees any more fades
 * ({@link Contact}). There is no other source: an enemy that nobody has seen or felt is not in here.
 */
public final class Picture {
    /** Enemies kept at most: the ones known least go first. */
    public static final int MOST = 48;
    /** Ticks a blow out of the dark is remembered. */
    static final int HUNCH = 80;
    static final int OWNER_BIT = 1 << 31;

    /** A blow from somewhere: its direction is known, what did it is not. */
    public record Hunch(V3 at, long since) { }

    private final Map<Integer, Contact> contacts = new LinkedHashMap<>();
    private Hunch hunch;

    /** The wingman at {@code place} sees it; {@code place} below 0 is the owner. */
    public Contact see(int id, Contact.Sight s, int place, long now) {
        if (!s.pos().finite()) return null;
        Contact c = contacts.get(id);
        int bit = place < 0 ? OWNER_BIT : 1 << Math.min(30, place);
        if (c == null) {
            c = new Contact(id, s, now);
            c.seers = bit;
            contacts.put(id, c);
        } else c.see(s, bit, now);
        if (hunch != null && hunch.at.dist2(s.pos()) < 36) hunch = null;
        return c;
    }

    /** Nobody sees it, but somebody hears it: the squad knows where it is, and that it is only a guess. */
    public Contact hear(int id, Contact.Sight s, long now) {
        if (!s.pos().finite()) return null;
        Contact c = contacts.computeIfAbsent(id, i -> new Contact(i, s, now - Contact.NOW - 1));
        if (c.age(now) > Contact.NOW) c.hear(s, now);
        return c;
    }

    public Contact get(int id) { return contacts.get(id); }
    public Collection<Contact> all() { return contacts.values(); }
    public int size() { return contacts.size(); }

    /** Dead, or no enemy any more. */
    public void drop(int id) { contacts.remove(id); }

    /** Somebody looked where it should be and it is not there. */
    public void notThere(int id, long now) {
        Contact c = contacts.get(id);
        if (c != null && c.age(now) > Contact.NOW) contacts.remove(id);
    }

    /** Hurt by something nobody sees, from {@code dir} of {@code at}. */
    public void feltFrom(V3 at, V3 dir, long now) { hunch = new Hunch(at.mad(dir.unitOr(V3.ZERO), 10), now); }

    /** The place a blow came from that nobody has found an enemy for, or null. */
    public Hunch hunch(long now) { return hunch != null && now - hunch.since <= HUNCH ? hunch : null; }

    /** Forgets what has faded, and the least sure when there are too many. */
    public void tick(long now) {
        contacts.values().removeIf(c -> c.known(now) == Contact.Known.GONE);
        if (contacts.size() > MOST) {
            List<Contact> order = new ArrayList<>(contacts.values());
            order.sort(Comparator.comparingDouble((Contact c) -> c.sure(now)).thenComparingInt(c -> c.id));
            for (int i = 0; i < order.size() - MOST; i++) contacts.remove(order.get(i).id);
        }
    }

    public void felt(int id, Kit.Arm arm, double did, double should, long now) {
        Contact c = contacts.get(id);
        if (c != null) c.felt(arm, did, should, now);
    }

    public void struck(int id, long now) {
        Contact c = contacts.get(id);
        if (c != null) c.struck(now);
    }

    public void clear() { contacts.clear(); hunch = null; }
}
