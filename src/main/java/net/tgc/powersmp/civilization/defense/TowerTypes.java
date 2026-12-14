package net.tgc.powersmp.civilization.defense;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** All kinds of towers. */
public final class TowerTypes {
    private static final Map<String, TowerType> TYPES = new LinkedHashMap<>();

    static {
        add(new ArcherTower());
        add(new CannonTower());
        add(new MagicTower());
    }

    private TowerTypes() {}

    private static void add(TowerType type) {
        TYPES.put(type.id(), type);
    }

    /** Null if there is no such type. */
    public static TowerType get(String id) {
        return TYPES.get(id);
    }

    public static Collection<TowerType> all() {
        return Collections.unmodifiableCollection(TYPES.values());
    }
}
