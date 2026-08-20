package fr.pikofr.minigames.arena;

/**
 * Cycle de vie commun aux arènes "multi-joueurs" (Spleef, Bedwars).
 * Le parkour n'utilise pas cet état car chaque joueur y a sa propre session.
 */
public enum GameState {
    /** En attente de joueurs, en dessous du minimum requis. */
    WAITING,
    /** Le minimum de joueurs est atteint, le compte à rebours est lancé. */
    STARTING,
    /** La partie est en cours. */
    RUNNING,
    /** La partie vient de se terminer, l'arène se réinitialise. */
    ENDING
}
