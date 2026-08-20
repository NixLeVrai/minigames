package fr.pikofr.minigames.arena;

import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Compte à rebours réutilisable (utilisé par Spleef et Bedwars avant le
 * lancement d'une partie). Peut être annulé si le nombre de joueurs
 * repasse sous le minimum requis.
 */
public class CountdownTask {

    private final Plugin plugin;
    private final int startSeconds;
    private final IntConsumer onTick;
    private final Runnable onFinish;
    private final Consumer<Boolean> onCancelled;

    private BukkitTask task;
    private int remaining;
    private boolean cancelledFlag = false;

    public CountdownTask(Plugin plugin, int startSeconds, IntConsumer onTick, Runnable onFinish, Consumer<Boolean> onCancelled) {
        this.plugin = plugin;
        this.startSeconds = startSeconds;
        this.onTick = onTick;
        this.onFinish = onFinish;
        this.onCancelled = onCancelled;
        this.remaining = startSeconds;
    }

    public void start() {
        remaining = startSeconds;
        task = new BukkitRunnable() {
            @Override
            public void run() {
                if (cancelledFlag) {
                    this.cancel();
                    return;
                }
                if (remaining <= 0) {
                    this.cancel();
                    onFinish.run();
                    return;
                }
                onTick.accept(remaining);
                remaining--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    /** Annule le compte à rebours (par exemple si un joueur quitte). */
    public void cancel() {
        cancelledFlag = true;
        if (task != null) {
            task.cancel();
        }
        if (onCancelled != null) {
            onCancelled.accept(true);
        }
    }
}
