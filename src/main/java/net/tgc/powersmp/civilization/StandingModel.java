package net.tgc.powersmp.civilization;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * An item model standing in the world, with a hitbox that can be clicked. It is never saved
 * with the world. Whoever owns it creates it again from the saved data.
 */
public final class StandingModel {
    private static final String TAG = "powersmp_model";

    private final ItemDisplay display;
    private final Interaction hitbox;
    private final float scale;

    public StandingModel(Location floor, ItemStack item, float scale, float width, float height) {
        this.scale = scale;
        display = floor.getWorld().spawn(floor, ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setItemStack(item);
            entity.setShadowRadius(scale / 2);
            entity.setTransformation(shape(1));
        });
        hitbox = floor.getWorld().spawn(floor, Interaction.class, entity -> {
            entity.setPersistent(false);
            entity.setInteractionWidth(width);
            entity.setInteractionHeight(height);
            entity.setResponsive(true);
            entity.addScoreboardTag(TAG);
        });
    }

    static boolean isHitbox(Entity entity) {
        return entity instanceof Interaction && entity.getScoreboardTags().contains(TAG);
    }

    public Interaction hitbox() {
        return hitbox;
    }

    /** False after its chunk was unloaded. */
    public boolean isValid() {
        return display.isValid() && hitbox.isValid();
    }

    /** Presses the model down, 1 is its full height. */
    public void setHeight(float part) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(8);
        display.setTransformation(shape(part));
    }

    public void remove() {
        display.remove();
        hitbox.remove();
    }

    // Models are centred on the entity, so they are lifted onto the floor.
    private Transformation shape(float part) {
        return new Transformation(new Vector3f(0, scale * part / 2, 0), new Quaternionf(),
                new Vector3f(scale, scale * part, scale), new Quaternionf());
    }
}
