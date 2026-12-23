package org.Cry_Legende.sHFastTournament;

import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;

public class PlaceholderHook extends PlaceholderExpansion {

    private final SHFastTournament plugin;

    public PlaceholderHook(SHFastTournament plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String getIdentifier() {
        return "shfasttournament";
    }

    @Override
    public String getAuthor() {
        return String.join(", ", plugin.getPluginMeta().getAuthors());
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    /** Texte avec les placeholders du joueur remplacés (PlaceholderAPI doit être activé). */
    static String parse(Player player, String text) {
        return PlaceholderAPI.setPlaceholders(player, text);
    }

    @Override
    public String onPlaceholderRequest(Player player, String identifier) {
        if (player == null) return "";
        if ("wins".equals(identifier)) {
            return String.valueOf(plugin.getWins(player.getUniqueId()));
        }
        // %shfasttournament_threshold% : part des points du 3e à atteindre pour la récompense de participation, en %
        if ("threshold".equals(identifier)) {
            return String.valueOf(Math.round(SHFastTournament.participationThreshold() * 100));
        }
        // %shfasttournament_gains_top1% (top2, top3, participation) : une ligne par gain, pour le lore d'un menu
        if (identifier.startsWith("gains_")) {
            String reward = plugin.getConfig().getString("settings.log.rewards." + identifier.substring("gains_".length()));
            return reward == null ? "" : GainLines.of(reward, Messages.get("gain-line", "&8&l ▪ &e%gain%"));
        }
        return null;
    }
}
