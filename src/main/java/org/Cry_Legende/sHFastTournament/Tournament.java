package org.Cry_Legende.sHFastTournament;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Tournament {

    /** Cherche dans le jeu un nom écrit dans « objective » ou « blacklist ». */
    interface Names {
        /** Les identifiants (en majuscules) que ce nom désigne, plusieurs pour une famille « #logs », vide s'il n'existe pas. */
        Set<String> find(Kind kind, String name);
    }

    private final String id;
    private final boolean enabled;
    private final int time; // durée en minutes
    private final String displayName;
    private final String description;
    private final String type;
    private final Kind kind;
    private final String objective;
    private final String pointsName;
    private final Set<String> worldsBlacklist;
    // Couleur de la boss bar ; BLANC si la valeur de config n'en est pas une
    private final BossBar.Color barColor;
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
    // Ce qui ne s'appliquera pas comme le staff l'a écrit, une phrase chacun, pour le dire au chargement
    private final List<String> problems = new ArrayList<>();

    Tournament(String id, ConfigurationSection section, Names names) {
        this.id = id;
        this.enabled = section.getBoolean("enabled", false);
        this.time = Math.max(1, section.getInt("time", 1)); // 0 ferait diviser la progression par zéro
        if (section.getInt("time", 0) < 1) {
            problems.add("time doit être un nombre de minutes, au moins 1 : 1 minute prise.");
        }
        this.displayName = section.getString("display-name", "Tournament");
        this.description = section.getString("description", "");
        this.type = section.getString("type", "NONE");
        this.kind = Kind.of(type);
        if (kind == Kind.OTHER) {
            problems.add("type « " + type + " » inconnu, ce tournoi ne comptera aucun point.");
        }
        this.objective = section.getString("objective", "NONE");
        if (kind.readsObjective() && !section.isSet("objective")) {
            problems.add("objective n'est pas écrit. NONE = tout compte ; un nom qui commence par # se met entre guillemets.");
        }
        this.pointsName = section.getString("points-name", "points");
        String bossBar = section.getString("boss-bar", "NONE");
        this.worldsBlacklist = Set.copyOf(section.getStringList("worlds-blacklist"));
        BossBar.Color color = parseColor(bossBar);
        this.barColor = color != null ? color : BossBar.Color.WHITE;
        if (color == null && !"NONE".equalsIgnoreCase(bossBar)) {
            problems.add("boss-bar « " + bossBar + " » n'est pas une couleur de barre (BLUE, GREEN, PINK, PURPLE, RED, WHITE, YELLOW), elle sera blanche.");
        }
        this.startCommands = List.copyOf(section.getStringList("start-commands"));
        this.endCommands = List.copyOf(section.getStringList("end-commands"));
        this.anyObjective = "NONE".equalsIgnoreCase(objective);
        this.objectiveIds = ids("objective", objective, names);
        this.blacklistIds = ids("blacklist", section.getString("blacklist", "NONE"), names);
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

    /** Les identifiants d'une liste séparée par des virgules, ceux de ses familles compris. Un nom inconnu est noté dans {@link #problems()}. */
    private Set<String> ids(String option, String raw, Names names) {
        Set<String> ids = new HashSet<>();
        if (raw == null || "NONE".equalsIgnoreCase(raw)) {
            return ids;
        }
        for (String part : raw.split(",")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            Set<String> found = names.find(kind, name);
            if (found.isEmpty()) {
                problems.add(option + " : « " + name + " » n'existe pas dans le jeu pour un tournoi " + kind + ", ce nom est ignoré.");
            }
            ids.addAll(found);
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

    public String getPointsName() {
        return pointsName;
    }

    /** Vrai si rien ne compte dans ce monde (worlds-blacklist). */
    boolean isWorldBlacklisted(String world) {
        return worldsBlacklist.contains(world);
    }

    BossBar.Color barColor() {
        return barColor;
    }

    /** Ce qui ne s'appliquera pas comme le staff l'a écrit, une phrase chacun ; vide quand tout est bon. */
    List<String> problems() {
        return List.copyOf(problems);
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
