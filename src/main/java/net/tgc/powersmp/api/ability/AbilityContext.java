package net.tgc.powersmp.api.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;

public class AbilityContext {
    private final Player player;
    private final AbilityTrigger trigger;
    private final Event event;
    private final ItemStack item;

    public AbilityContext(Player player, AbilityTrigger trigger, Event event, ItemStack item) {
        this.player = player;
        this.trigger = trigger;
        this.event = event;
        this.item = item;
    }

    public Player getPlayer() { return player; }
    public AbilityTrigger getTrigger() { return trigger; }
    public Event getEvent() { return event; }
    /** The item whose ability was used. */
    public ItemStack getItem() { return item; }
}
