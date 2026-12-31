package lab;

/** What decides: the squad's thinking for one tick. It sets each drone's velocity and asks the {@link Sim} for blows and shots. */
interface Policy {
    String name();
    void tick(Sim s);
    /** The suits have parts that wear, and one that is shot down can be caught: what 0.1.11.450 brought. */
    default boolean aegis() { return false; }
    /** A blow on a drone, whose doing it was if that was seen. */
    default void hurt(Sim s, Drone d, Mob by, double much) { }
    default void downed(Sim s, Mob m) { }
    default void did(Sim s, Drone d, Mob m, double did, double should) { }
}
