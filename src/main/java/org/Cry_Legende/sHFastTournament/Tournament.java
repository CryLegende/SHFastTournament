package org.Cry_Legende.sHFastTournament;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Tournament {

    private final String id;
    private final boolean enabled;
    private final int time; // durée en minutes
    private final String displayName;
    private final String description;
    private final String type;
    private final Kind kind;
    private final String objective;
    private final String blacklist;
    private final String pointsName;
    private final String bossBar;
    private final Set<String> worldsBlacklist;
    // Couleur de la boss bar ; BLANC si la valeur de config n'en est pas une
    private final BossBar.Color barColor;
    // Valeur de boss-bar qui n'est pas une couleur (hors NONE), pour la signaler au chargement ; nulle sinon
    private final String invalidBarColor;
    // Commandes console du début et de la fin du tournoi, sur chaque serveur qui le suit
    private final List<String> startCommands;
    private final List<String> endCommands;
    // Listes d'IDs lues une fois (et non à chaque événement) : en majuscules, sans espaces autour des virgules
    private final boolean anyObjective;
    private final Set<String> objectiveIds;
    private final Set<String> blacklistIds;
    // BLOCK_BREAK et CROPS_BREAK : seule la casse du joueur compte, pas celle qu'un autre plugin émet à sa place
    private final boolean ignorePluginBreaks;
    // FISHING : facteur du délai avant la touche pendant ce tournoi (0,5 = deux fois plus vite), 1 = inchangé
    private final double waitMultiplier;

    public Tournament(String id, ConfigurationSection section) {
        this.id = id;
        this.enabled = section.getBoolean("enabled", false);
        this.time = Math.max(1, section.getInt("time", 1)); // 0 ferait diviser la progression par zéro
        this.displayName = section.getString("display-name", "Tournament");
        this.description = section.getString("description", "");
        this.type = section.getString("type", "NONE");
        this.kind = Kind.of(type);
        this.objective = section.getString("objective", "NONE");
        this.blacklist = section.getString("blacklist", "NONE");
        this.pointsName = section.getString("points-name", "points");
        this.bossBar = section.getString("boss-bar", "NONE");
        this.worldsBlacklist = Set.copyOf(section.getStringList("worlds-blacklist"));
        BossBar.Color color = parseColor(bossBar);
        this.barColor = color != null ? color : BossBar.Color.WHITE;
        this.invalidBarColor = color == null && !"NONE".equalsIgnoreCase(bossBar) ? bossBar : null;
        this.startCommands = List.copyOf(section.getStringList("start-commands"));
        this.endCommands = List.copyOf(section.getStringList("end-commands"));
        this.anyObjective = "NONE".equalsIgnoreCase(objective);
        this.objectiveIds = parseIds(objective);
        this.blacklistIds = parseIds(blacklist);
        this.ignorePluginBreaks = section.getBoolean("ignore-plugin-breaks", false);
        this.waitMultiplier = FishingSpeed.multiplier(section.getDouble("wait-multiplier", 1.0));
    }

    private static BossBar.Color parseColor(String name) {
        try {
            return BossBar.Color.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Set<String> parseIds(String raw) {
        Set<String> ids = new HashSet<>();
        if (raw == null || "NONE".equalsIgnoreCase(raw)) {
            return ids;
        }
        for (String part : raw.split(",")) {
            String id = part.trim().toUpperCase(Locale.ROOT);
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** Vrai si l'objectif est "NONE" ou si l'ID fait partie de la liste (ID en majuscules). */
    public boolean acceptsObjective(String id) {
        return anyObjective || objectiveIds.contains(id);
    }

    /** Vrai si l'ID est dans la blacklist du tournoi (ID en majuscules). */
    public boolean isBlacklisted(String id) {
        return blacklistIds.contains(id);
    }

    public String getId() {
        return id;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getTime() {
        return time;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public String getType() {
        return type;
    }

    Kind kind() {
        return kind;
    }

    public String getObjective() {
        return objective;
    }

    public String getBlacklist() {
        return blacklist;
    }

    public String getPointsName() {
        return pointsName;
    }

    public String getBossBar() {
        return bossBar;
    }

    /** Vrai si rien ne compte dans ce monde (worlds-blacklist). */
    boolean isWorldBlacklisted(String world) {
        return worldsBlacklist.contains(world);
    }

    BossBar.Color barColor() {
        return barColor;
    }

    /** La valeur de boss-bar quand ce n'est pas une couleur de boss bar (la barre est alors blanche), sinon nul. */
    String invalidBarColor() {
        return invalidBarColor;
    }

    public List<String> getStartCommands() {
        return startCommands;
    }

    public List<String> getEndCommands() {
        return endCommands;
    }

    /** Vrai si une casse émise par un autre plugin (enchant de zone, abattage d'arbre) ne compte pas. */
    boolean ignorePluginBreaks() {
        return ignorePluginBreaks;
    }

    /** Facteur du délai avant la touche des joueurs qui pêchent pendant ce tournoi ; 1 = aucun changement. */
    double waitMultiplier() {
        return waitMultiplier;
    }

    /** Tournoi dont les points sont la hausse d'un placeholder ('objective'). */
    public boolean isPlaceholder() {
        return "PLACEHOLDER".equalsIgnoreCase(type);
    }
}
