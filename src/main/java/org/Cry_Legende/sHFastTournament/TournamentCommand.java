package org.Cry_Legende.sHFastTournament;

import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /shfasttournament (alias /tournament) : start, stop, info, status, custom et reload. */
public class TournamentCommand implements CommandExecutor {

    /** Sous-commandes dans l'ordre d'affichage ; chacune demande {@code shfasttournament.admin.<nom>}. */
    static final List<String> SUBS = List.of("start", "stop", "info", "status", "custom", "reload");
    static final String PERMISSION_PREFIX = "shfasttournament.admin.";

    /** Sous-commandes que l'expéditeur peut utiliser. */
    static List<String> allowed(CommandSender sender) {
        List<String> names = new ArrayList<>();
        for (String sub : SUBS) {
            if (sender.hasPermission(PERMISSION_PREFIX + sub)) {
                names.add(sub);
            }
        }
        return names;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        List<String> allowed = allowed(sender);
        if (allowed.isEmpty()) {
            sender.sendMessage(message("no-perm"));
            return true;
        }

        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!allowed.contains(sub)) {
            sender.sendMessage(message("usage", "%subs%", String.join("|", allowed)));
            return true;
        }

        switch (sub) {
            case "reload":
                String error = SHFastTournament.getInstance().reload();
                if (error == null) {
                    sender.sendMessage(message("reloaded"));
                } else {
                    sender.sendMessage(message("reload-failed", "%error%", error));
                }
                break;
            case "start":
                if (args.length < 2) {
                    sender.sendMessage(message("usage-start"));
                    return true;
                }
                String id = args[1];
                Tournament tournament = SHFastTournament.getInstance().getTournamentManager().getTournament(id);
                if (tournament == null) {
                    sender.sendMessage(message("not-an-id", "&7&l« &c&lSH &8&l» &7Le tournoi d'id &c%event-id%&7 n'existe pas.", "%event-id%", id));
                    return true;
                }
                if (args.length >= 3 && args[2].equalsIgnoreCase("queue") && SHFastTournament.getInstance().getTournamentManager().mustWait()) {
                    if (SHFastTournament.getInstance().getTournamentManager().enqueue(tournament)) {
                        sender.sendMessage(message("start-queued", "%event-name%", tournament.getDisplayName()));
                    } else {
                        sender.sendMessage(message("already-queued", "%event-name%", tournament.getDisplayName()));
                    }
                    return true;
                }
                // Si un tournoi est déjà actif
                if (SHFastTournament.getInstance().getTournamentManager().getActiveTournament() != null) {
                    if (args.length >= 3 && args[2].equalsIgnoreCase("force")) {
                        SHFastTournament.getInstance().getTournamentManager().getActiveTournament().stopTournament();
                        SHFastTournament.getInstance().getTournamentManager().setActiveTournament(null);
                        sender.sendMessage(message("start-forced"));
                    } else {
                        sender.sendMessage(message("already-playing", "%event-id%", id));
                        return true;
                    }
                }
                // Utilisation de la méthode startTournament du TournamentManager
                SHFastTournament.getInstance().getTournamentManager().startTournament(tournament);
                sender.sendMessage(message("start-success", "%event-name%", tournament.getDisplayName()));
                break;
            case "stop":
                ActiveTournament active = SHFastTournament.getInstance().getTournamentManager().getActiveTournament();
                if (active == null) {
                    sender.sendMessage(message("stop-fail"));
                    return true;
                }
                active.stopTournament();
                SHFastTournament.getInstance().getTournamentManager().setActiveTournament(null);
                sender.sendMessage(message("stop-success"));
                break;
            case "info":
                sender.sendMessage(message("info-header"));
                SHFastTournament.getInstance().getTournamentManager().getTournaments().values().stream()
                    .filter(Tournament::isEnabled)
                    .forEach(t -> sender.sendMessage(message("info-line", "%event-id%", t.getId(), "%event-name%", t.getDisplayName())));
                break;
            case "custom":
                // Utilisation : /shfasttournament custom <id> <player>
                if (args.length < 3) {
                    sender.sendMessage(message("usage-custom", "&7&l« &c&lSH &8&l» &7Utilisation : &c/shfasttournament custom <id> <player>&7."));
                    return true;
                }
                String customId = args[1];
                String playerName = args[2];
                ActiveTournament activeCustom = SHFastTournament.getInstance().getTournamentManager().getActiveTournament();
                if (activeCustom == null) {
                    return true;
                }
                Tournament currentTournament = activeCustom.getTournament();
                // Vérifier que le tournoi est de type CUSTOM
                if (activeCustom.kind() != Kind.CUSTOM) {
                    return true;
                }
                // Utilisation de la variable "objective" comme identifiant pour le tournoi CUSTOM
                if (!customId.equalsIgnoreCase(currentTournament.getObjective())) {
                    return true;
                }
                var target = org.bukkit.Bukkit.getPlayerExact(playerName);
                if (target == null) {
                    sender.sendMessage(message("custom-offline", "&7&l« &c&lSH &8&l» &7Le joueur &c%player%&7 n'est pas en ligne.", "%player%", playerName));
                    return true;
                }
                activeCustom.addScore(target, 1);
                // Appel par un autre plugin depuis la console (ex. une seconde de règne du roi du spawn) : pas de spam
                if (sender instanceof org.bukkit.entity.Player) {
                    sender.sendMessage(message("custom-point-added", "&7&l« &a&lSH &8&l» &7Un point a été ajouté pour &a%player%&7.", "%player%", target.getName()));
                }
                break;
            case "status":
                sendTournamentStatus(sender);
                break;
            default:
                sender.sendMessage(message("usage", "%subs%", String.join("|", allowed)));
        }
        return true;
    }

    private void sendTournamentStatus(CommandSender sender) {
        ActiveTournament active = SHFastTournament.getInstance().getTournamentManager().getActiveTournament();
        if (active == null) {
            sender.sendMessage(message("status-no-active"));
            sendQueue(sender);
            return;
        }

        Tournament tournament = active.getTournament();
        int remaining = active.getRemainingSeconds();
        int elapsed = active.getElapsedSeconds();
        int duration = tournament.getTime() * 60;

        String leaderName = Messages.get("status-no-leader");
        String leaderPoints = "0";
        // Même ordre que le podium : à égalité, l'ordre alphabétique des pseudos
        Map.Entry<UUID, Double> topEntry = active.leader();
        if (topEntry != null) {
            leaderName = active.nameOf(topEntry.getKey());
            leaderPoints = String.valueOf((int) Math.round(topEntry.getValue()));
        }

        for (String line : Messages.getList("tournament-status")) {
            String msg = line
                .replace("%event-id%", tournament.getId())
                .replace("%event-name%", tournament.getDisplayName())
                .replace("%event-type%", tournament.getType())
                .replace("%points-name%", tournament.getPointsName())
                .replace("%participants%", String.valueOf(active.getParticipantCount()))
                .replace("%time-left%", formatTime(remaining))
                .replace("%time-elapsed%", formatTime(elapsed))
                .replace("%time-total%", formatTime(duration))
                .replace("%leader%", leaderName)
                .replace("%leader-points%", leaderPoints);
            sender.sendMessage(colorize(msg));
        }
        sendQueue(sender);
    }

    /** Les tournois en attente, s'il y en a. */
    private void sendQueue(CommandSender sender) {
        List<String> queued = SHFastTournament.getInstance().getTournamentManager().queued();
        if (!queued.isEmpty()) {
            sender.sendMessage(message("status-queue", "%event-ids%", String.join(", ", queued)));
        }
    }

    private String formatTime(int seconds) {
        return ActiveTournament.formatTime(seconds);
    }

    private Component message(String key, String... placeholders) {
        String text = Messages.get(key);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            text = text.replace(placeholders[i], placeholders[i + 1]);
        }
        return colorize(text);
    }

    private Component colorize(String input) {
        return Texte.component(input);
    }
}
