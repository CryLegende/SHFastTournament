package org.Cry_Legende.sHFastTournament;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHFastTournament.network.TournamentDatabase;
import org.Cry_Legende.sHFastTournament.network.TournamentDatabase.Result;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class ActiveTournament extends BukkitRunnable {

    /** Tournoi partagé entre serveurs (SHNetwork) : c'est le meneur qui conclut, pas ce serveur. */
    interface NetworkRun {

        /** Appelé chaque seconde une fois l'heure de fin passée, tant que l'annonce du meneur n'est pas arrivée. */
        void timeUp(ActiveTournament tournament);
    }

    private final Tournament tournament;
    // Alimenté depuis le thread de chaque monde (mort d'un mob, dégâts, ramassage), d'où une collection concurrente
    private final ScoreBook scores;
    // Nul pour un tournoi local à ce serveur
    private final NetworkRun network;
    // BossBar personnalisée pour chaque joueur, avec l'objet Player auquel elle est montrée (une reconnexion en crée un autre)
    private final Map<UUID, Bar> playerBossBars = new ConcurrentHashMap<>();
    private final Kind kind;
    private final long startTime;
    private final long endTime;
    // Textes de la boss bar et de l'action bar, découpés une fois et redécoupés si messages.yml change
    private volatile Cached barCache;
    private volatile Cached actionCache;
    // Classement calculé une fois par changement de scores (et non une fois par joueur et par seconde)
    private volatile Map<UUID, Integer> rankCache = new HashMap<>();
    private volatile boolean ranksDirty = false;
    private volatile boolean closed = false;
    // Mi-temps : le message de position part une seule fois (déjà fait pour un serveur qui rejoint après la mi-temps)
    private volatile boolean halftimeDone = false;
    // Blocs posés pendant le tournoi : les casser ne rapporte rien (boucle pose/casse, minerai au Toucher de soie)
    private final Set<BlockKey> placedBlocks = ConcurrentHashMap.newKeySet();
    // Positions déjà comptées en BLOCK_PLACE : reposer au même endroit ne rapporte plus
    private final Set<BlockKey> scoredPlacements = ConcurrentHashMap.newKeySet();
    // Tournoi JUMP : instant du dernier saut compté de chaque joueur
    private final JumpFilter jumpFilter = new JumpFilter();
    // Tournoi PLACEHOLDER : dernière valeur lue de chaque joueur connecté (nul pour les autres types)
    private final PlaceholderGains gains;
    private boolean placeholderWarned = false;
    // Les commandes de fin ne partent qu'une fois, quelle que soit la façon dont le tournoi se ferme
    private final AtomicBoolean endCommandsRun = new AtomicBoolean();

    private record Bar(Player viewer, BossBar bar) {
    }

    /** Un texte de messages.yml et son découpage. */
    private record Cached(String text, BarTemplate template) {
    }

    /** Position d'un bloc, indépendante de l'objet Block (qui ne doit pas être conservé). */
    record BlockKey(UUID world, int x, int y, int z) {
        static BlockKey of(Block block) {
            return new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    /** Tournoi local : démarre maintenant, points gardés sur ce serveur. */
    public ActiveTournament(Tournament tournament) {
        this(tournament, new LocalScoreBook(), null, System.currentTimeMillis(), tournament.getTime() * 60L * 1000L, true);
    }

    /**
     * @param network  non nul pour un tournoi partagé
     * @param announce vrai pour annoncer le début (son et messages) ; faux quand ce serveur rejoint un tournoi déjà commencé
     */
    ActiveTournament(Tournament tournament, ScoreBook scores, NetworkRun network, long startTime, long durationMillis, boolean announce) {
        this.tournament = tournament;
        this.kind = tournament.kind();
        this.scores = scores;
        this.network = network;
        this.startTime = startTime;
        this.endTime = startTime + durationMillis;
        scores.onChange(() -> ranksDirty = true);
        this.halftimeDone = !halftimeEnabled() || (!announce && System.currentTimeMillis() >= halftimeMoment());
        this.gains = tournament.isPlaceholder() ? new PlaceholderGains() : null;
        if (announce) {
            announceStart();
        }
        runCommands(tournament.getStartCommands(), "début");
        // Valeurs de départ des joueurs déjà connectés : leurs gains comptent dès maintenant
        pollPlaceholder();
    }

    /**
     * Commandes console du tournoi. %seconds% = secondes restantes (pour qu'une commande de début s'arrête d'elle-même
     * à la fin, même si la commande de fin ne part pas), %tournament% = id du tournoi.
     */
    private void runCommands(List<String> commands, String when) {
        String seconds = String.valueOf(Math.max(1, getRemainingSeconds()));
        for (String raw : commands) {
            String cmd = raw.trim().replace("%seconds%", seconds).replace("%tournament%", tournament.getId());
            if (cmd.startsWith("/")) {
                cmd = cmd.substring(1);
            }
            if (cmd.isEmpty()) {
                continue;
            }
            try {
                if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd)) {
                    SHFastTournament.getInstance().getLogger().warning("Commande de " + when + " du tournoi " + tournament.getId() + " refusée '" + cmd + "'");
                }
            } catch (RuntimeException e) {
                SHFastTournament.getInstance().getLogger().warning("Commande de " + when + " du tournoi " + tournament.getId() + " en échec '" + cmd + "' : " + e.getMessage());
            }
        }
    }

    /** Commandes de fin, une seule fois (fin normale, arrêt, remplacement par un autre tournoi, arrêt du plugin). */
    private void runEndCommands() {
        if (endCommandsRun.compareAndSet(false, true)) {
            runCommands(tournament.getEndCommands(), "fin");
        }
    }

    /** Tournoi PLACEHOLDER, fil principal : ajoute à chaque joueur connecté ce que son placeholder a gagné depuis la dernière lecture. */
    private void pollPlaceholder() {
        if (gains == null) {
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            if (!placeholderWarned) {
                placeholderWarned = true;
                SHFastTournament.getInstance().getLogger().warning("Tournoi " + tournament.getId() + " de type PLACEHOLDER sans PlaceholderAPI : aucun point ne sera compté.");
            }
            return;
        }
        Set<UUID> online = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            online.add(player.getUniqueId());
            double gain = gains.read(player.getUniqueId(), player, PlaceholderHook.parse(player, tournament.getObjective()));
            if (gain > 0) {
                addScore(player, gain);
            }
        }
        gains.retain(online);
    }

    /** Son et messages de début. */
    private void announceStart() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            playSound(player, "tournament-start");
        }
        List<String> startMessages = Messages.getList("tournament-start");
        for (String line : startMessages) {
            String msg = line.replace("%event-name%", tournament.getDisplayName())
                .replace("%duration%", Messages.get("duration", "%minutes% min").replace("%minutes%", String.valueOf(tournament.getTime())))
                .replace("%description%", tournament.getDescription());
            Texte.broadcast(msg);
        }
        for (String note : ruleNotes()) {
            Texte.broadcast(note);
        }
    }

    /**
     * Les règles de ce tournoi que le joueur ne devine pas, une ligne chacune sous l'annonce (début, et connexion pendant le
     * tournoi) : casses des enchants non comptées, touches plus rapides, coups plafonnés à la vie de la cible. Vide quand
     * aucune ne s'applique ; un texte vide dans messages.yml supprime sa ligne.
     */
    List<String> ruleNotes() {
        List<String> notes = new ArrayList<>(3);
        if (tournament.ignorePluginBreaks() && (kind == Kind.BLOCK_BREAK || kind == Kind.CROPS_BREAK)) {
            addNote(notes, Messages.get("note-plugin-breaks"));
        }
        if (kind == Kind.FISHING && tournament.waitMultiplier() != 1.0) {
            addNote(notes, Messages.get("note-fishing-speed").replace("%speed%", FishingSpeed.speedText(tournament.waitMultiplier())));
        }
        if (kind == Kind.MAKE_DAMAGE && SHFastTournament.getInstance().capDamageToHealth()) {
            addNote(notes, Messages.get("note-damage-cap"));
        }
        return notes;
    }

    private static void addNote(List<String> notes, String text) {
        if (!text.isBlank()) {
            notes.add(text);
        }
    }

    /**
     * Joue à {@code player} le son settings.sounds.{@code key}, avec {@code key}-volume et {@code key}-pitch.
     * Vide ou none : aucun son. Un nom inconnu est signalé en console et ne joue rien.
     */
    private static void playSound(Player player, String key) {
        FileConfiguration config = SHFastTournament.getInstance().getConfig();
        String path = "settings.sounds." + key;
        String raw = config.getString(path, "");
        if ("tournament-end-reward".equals(key) && !config.isSet(path) && config.isSet("settings.sounds.tournament-end")) {
            // Ancienne clé unique de fin (avant la séparation par place) : elle reste le son des places payées
            raw = config.getString("settings.sounds.tournament-end", "");
        }
        if (raw == null || raw.isBlank() || raw.trim().equalsIgnoreCase("none")) return;
        org.bukkit.Sound sound = sound(raw);
        if (sound == null) {
            Bukkit.getLogger().warning("Son invalide pour " + key + ": " + raw);
            return;
        }
        player.playSound(player.getLocation(), sound,
            (float) config.getDouble(path + "-volume", 1.0), (float) config.getDouble(path + "-pitch", 1.0));
    }

    /**
     * Sons de fin, chacun pour soi : le 1er récompensé entend tournament-end-first, les autres places payées
     * tournament-end-reward, les participants sans récompense tournament-end-participant, les autres joueurs
     * tournament-end-others. {@code tiers} = palier de chaque participant (top1, top2, top3, participation, none).
     */
    private static void playEndSounds(Map<UUID, String> tiers) {
        FileConfiguration config = SHFastTournament.getInstance().getConfig();
        for (Player player : Bukkit.getOnlinePlayers()) {
            String tier = tiers.get(player.getUniqueId());
            String key;
            if (tier == null) {
                key = "tournament-end-others";
            } else if (TournamentDatabase.NO_TIER.equals(tier) || config.getStringList("settings.rewards." + tier).isEmpty()) {
                key = "tournament-end-participant";
            } else {
                key = "top1".equals(tier) ? "tournament-end-first" : "tournament-end-reward";
            }
            playSound(player, key);
        }
    }

    /** Son lu en config : ancien nom (ENTITY_PLAYER_LEVELUP) ou clé (minecraft:entity.player.levelup). */
    private static org.bukkit.Sound sound(String raw) {
        return NomsJeu.son(raw, null, null);
    }

    public Tournament getTournament() {
        return tournament;
    }

    Kind kind() {
        return kind;
    }

    public int getRemainingSeconds() {
        long currentTime = System.currentTimeMillis();
        int remaining = (int) ((endTime - currentTime) / 1000);
        return Math.max(0, remaining);
    }

    public int getElapsedSeconds() {
        long currentTime = System.currentTimeMillis();
        int elapsed = (int) ((currentTime - startTime) / 1000);
        return Math.max(0, elapsed);
    }

    public int getParticipantCount() {
        return scores.size();
    }

    public Map<UUID, Double> getScoresSnapshot() {
        return scores.snapshot();
    }

    public void addScore(Player player, double amount) {
        addScore(player.getUniqueId(), player.getName(), amount);
    }

    /** Ajoute des points à un joueur, connecté sur ce serveur ou sur un autre. */
    void addScore(UUID uuid, String name, double amount) {
        // Tournoi partagé : un point marqué après l'heure de fin n'est compté nulle part, tous les serveurs s'arrêtent à la même heure
        if (network != null && System.currentTimeMillis() >= endTime) return;
        scores.add(uuid, name, amount);
        ranksDirty = true;
    }

    public double getScore(Player player) {
        return scores.get(player.getUniqueId());
    }

    JumpFilter jumpFilter() {
        return jumpFilter;
    }

    /** Retient un bloc posé par un joueur pendant le tournoi. */
    public void markPlaced(Block block) {
        placedBlocks.add(BlockKey.of(block));
    }

    /** {@code true} si le bloc avait été posé pendant le tournoi ; il est oublié dans la foulée. */
    public boolean consumePlaced(Block block) {
        return placedBlocks.remove(BlockKey.of(block));
    }

    /** Suit les blocs posés que pousse ou tire un piston, pour qu'ils restent non comptés à leur nouvelle place. */
    public void movePlaced(List<Block> moved, BlockFace direction) {
        if (placedBlocks.isEmpty() || moved.isEmpty()) return;
        List<Block> tracked = new ArrayList<>();
        for (Block block : moved) {
            if (placedBlocks.remove(BlockKey.of(block))) tracked.add(block);
        }
        for (Block block : tracked) {
            placedBlocks.add(BlockKey.of(block.getRelative(direction)));
        }
    }

    /** {@code true} la première fois qu'une position est comptée en BLOCK_PLACE pendant ce tournoi. */
    public boolean firstPlacementAt(Block block) {
        return scoredPlacements.add(BlockKey.of(block));
    }

    /** Texte d'un modèle de messages.yml, redécoupé seulement quand le texte du fichier a changé (rechargement). */
    private BarTemplate barTemplate() {
        String text = Messages.get("boss-bar", "&5&lMini tournoi: &e%event-name% &7- %points% %points-name% - (&f%time%&7)");
        Cached cached = barCache;
        if (cached == null || !text.equals(cached.text())) {
            barCache = cached = new Cached(text, BarTemplate.parse(text));
        }
        return cached.template();
    }

    private Cached actionTemplate() {
        String text = Messages.get("actionbar", "&5&lMini tournoi: &e%points% &7%points-name% (&e%time% sec restantes&7)");
        Cached cached = actionCache;
        if (cached == null || !text.equals(cached.text())) {
            actionCache = cached = new Cached(text, BarTemplate.parse(text));
        }
        return cached;
    }

    /** Valeurs communes à tous les joueurs pour cette seconde ; le rang et les points se remplissent joueur par joueur. */
    private String[] barValues(BarTemplate template, int remainingSeconds, boolean actionBar) {
        String[] values = new String[BarTemplate.Slot.values().length];
        values[BarTemplate.Slot.EVENT_NAME.ordinal()] = tournament.getDisplayName();
        values[BarTemplate.Slot.TIME.ordinal()] = actionBar ? String.valueOf(remainingSeconds) : formatTime(remainingSeconds);
        values[BarTemplate.Slot.POINTS_NAME.ordinal()] = tournament.getPointsName();
        if (template.uses(BarTemplate.Slot.PARTICIPANTS)) {
            values[BarTemplate.Slot.PARTICIPANTS.ordinal()] = String.valueOf(getParticipantCount());
        }
        return values;
    }

    /** Texte de la boss bar d'un joueur (codes « & » non traduits). */
    private String bossBarText(BarTemplate template, String[] values, Player player) {
        values[BarTemplate.Slot.POINTS.ordinal()] = String.valueOf((int) Math.round(scores.get(player.getUniqueId())));
        if (template.uses(BarTemplate.Slot.RANK)) {
            int rank = getPlayerRank(player.getUniqueId());
            values[BarTemplate.Slot.RANK.ordinal()] = rank > 0 ? String.valueOf(rank) : Messages.get("no-rank", "-");
        }
        return template.render(values);
    }

    /** Tous les joueurs classés, du premier au dernier : points décroissants, à égalité l'ordre alphabétique des pseudos. */
    List<Entry<UUID, Double>> sortedRanking() {
        List<Entry<UUID, Double>> ranking = new ArrayList<>(scores.snapshot().entrySet());
        ranking.sort(Ranking.order(this::nameOf));
        return ranking;
    }

    /** Premier du classement, ou null si personne n'a marqué. */
    Entry<UUID, Double> leader() {
        List<Entry<UUID, Double>> ranking = sortedRanking();
        return ranking.isEmpty() ? null : ranking.get(0);
    }

    private int getPlayerRank(UUID playerId) {
        if (!scores.has(playerId)) {
            return -1;
        }

        if (ranksDirty) {
            // Remis à faux avant le calcul : un point marqué pendant le tri relance un calcul au prochain appel
            ranksDirty = false;
            List<Entry<UUID, Double>> ranking = sortedRanking();
            Map<UUID, Integer> ranks = new HashMap<>();
            for (int i = 0; i < ranking.size(); i++) {
                ranks.put(ranking.get(i).getKey(), i + 1);
            }
            rankCache = ranks;
        }
        return rankCache.getOrDefault(playerId, -1);
    }

    static String formatTime(int seconds) {
        int min = seconds / 60;
        int sec = seconds % 60;
        StringBuilder out = new StringBuilder(8);
        if (min < 10) out.append('0');
        out.append(min).append(':');
        if (sec < 10) out.append('0');
        return out.append(sec).toString();
    }

    private double getProgress() {
        double progress = (double) getRemainingSeconds() / (tournament.getTime() * 60);
        return Math.max(0, Math.min(1.0, progress));
    }

    /**
     * Crée une BossBar neuve pour le joueur et jette l'éventuelle ancienne.
     * Appelé à la connexion pour que la BossBar réapparaisse après une reconnexion.
     */
    public void attachBossBar(Player player) {
        detachBossBar(player);
        BarTemplate template = barTemplate();
        String text = bossBarText(template, barValues(template, getRemainingSeconds(), false), player);
        BossBar bossBar = BossBar.bossBar(Texte.component(text), (float) getProgress(), tournament.barColor(), BossBar.Overlay.PROGRESS);
        player.showBossBar(bossBar);
        playerBossBars.put(player.getUniqueId(), new Bar(player, bossBar));
    }

    /**
     * Retire la BossBar du joueur (déconnexion) pour ne pas garder une barre orpheline.
     */
    public void detachBossBar(Player player) {
        Bar previous = playerBossBars.remove(player.getUniqueId());
        if (previous != null) {
            hide(previous);
        }
    }

    private void hide(Bar entry) {
        if (entry.viewer().isOnline()) {
            entry.viewer().hideBossBar(entry.bar());
        }
    }

    private void hideAllBossBars() {
        for (Bar entry : playerBossBars.values()) {
            hide(entry);
        }
        playerBossBars.clear();
    }

    /**
     * Informe un joueur qui vient de se connecter qu'un mini tournoi est en cours.
     */
    public void sendJoinAnnouncement(Player player) {
        List<String> lines = Messages.getList("tournament-join");
        if (lines.isEmpty()) {
            return;
        }
        List<String> notes = ruleNotes();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            // Les règles se lisent avant la ligne vide qui ferme l'annonce
            if (i == lines.size() - 1 && line.isBlank()) {
                notes.forEach(note -> Texte.send(player, note));
                notes = List.of();
            }
            String msg = line.replace("%event-id%", tournament.getId())
                .replace("%event-name%", tournament.getDisplayName())
                .replace("%event-type%", tournament.getType())
                .replace("%description%", tournament.getDescription())
                .replace("%points-name%", tournament.getPointsName())
                .replace("%participants%", String.valueOf(getParticipantCount()))
                .replace("%time-left%", formatTime(getRemainingSeconds()))
                .replace("%time-elapsed%", formatTime(getElapsedSeconds()))
                .replace("%time-total%", formatTime(tournament.getTime() * 60));
            Texte.send(player, msg);
        }
        notes.forEach(note -> Texte.send(player, note));
    }

    @Override
    public void run() {
        pollPlaceholder();
        int remainingSeconds = getRemainingSeconds();
        if (remainingSeconds <= 0 && network != null) {
            // Tournoi partagé : le meneur conclut et annonce la fin à tous les serveurs, celui-ci attend son annonce
            network.timeUp(this);
            if (closed) return;
        } else if (remainingSeconds <= 0) {
            // Arrêtée avant la conclusion : une erreur pendant les récompenses ne doit pas relancer le tirage chaque seconde
            cancel();
            try {
                finishTournament();
            } catch (RuntimeException e) {
                SHFastTournament.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Erreur à la fin du tournoi " + tournament.getId(), e);
            } finally {
                hideAllBossBars();
                SHFastTournament.getInstance().getTournamentManager().setActiveTournament(null);
                runEndCommands();
            }
            return;
        }
        float progress = (float) getProgress();
        BarTemplate bossTemplate = barTemplate();
        String[] bossValues = barValues(bossTemplate, remainingSeconds, false);
        Cached action = actionTemplate();
        BarTemplate actionTpl = action.template();
        // Action bar : vide dans messages.yml = désactivée
        boolean actionBar = !action.text().trim().isEmpty();
        String[] actionValues = actionBar ? barValues(actionTpl, remainingSeconds, true) : null;
        // Les joueurs qui n'ont pas marqué ont tous le même texte : il n'est converti en composant qu'une fois par seconde
        Map<String, Component> components = new HashMap<>();

        for (Player player : Bukkit.getOnlinePlayers()) {
            Bar entry = playerBossBars.get(player.getUniqueId());
            // Une barre existante mais montrée à un autre objet joueur signifie que le joueur s'est reconnecté
            if (entry == null || entry.viewer() != player) {
                attachBossBar(player);
                entry = playerBossBars.get(player.getUniqueId());
            }
            String text = bossBarText(bossTemplate, bossValues, player);
            entry.bar().name(components.computeIfAbsent(text, Texte::component));
            entry.bar().progress(progress);

            if (actionBar && scores.has(player.getUniqueId())) {
                actionValues[BarTemplate.Slot.POINTS.ordinal()] = String.valueOf((int) Math.round(scores.get(player.getUniqueId())));
                if (actionTpl.uses(BarTemplate.Slot.RANK)) {
                    int rank = getPlayerRank(player.getUniqueId());
                    actionValues[BarTemplate.Slot.RANK.ordinal()] = rank > 0 ? String.valueOf(rank) : Messages.get("no-rank", "-");
                }
                String message = actionTpl.render(actionValues);
                if (!message.trim().isEmpty()) {
                    player.sendActionBar(components.computeIfAbsent(message, Texte::component));
                }
            }
        }
        if (!halftimeDone && System.currentTimeMillis() >= halftimeMoment()) {
            halftimeDone = true;
            sendHalftime();
        }
    }

    private static boolean halftimeEnabled() {
        return SHFastTournament.getInstance().getConfig().getBoolean("settings.halftime.enabled", true);
    }

    /** Instant de la mi-temps : settings.halftime.at % de la durée écoulés (50 par défaut, entre 10 et 90). */
    private long halftimeMoment() {
        double percent = SHFastTournament.getInstance().getConfig().getDouble("settings.halftime.at", 50);
        percent = Math.max(10, Math.min(90, percent));
        return startTime + (long) ((endTime - startTime) * percent / 100.0);
    }

    /**
     * Mi-temps : à chaque participant connecté, et à lui seul, le nombre de participants et sa place. Jamais de points ni
     * d'écart, pour que la quantité à faire pour monter reste inconnue.
     */
    private void sendHalftime() {
        String template = Messages.get("halftime");
        if (template.isBlank()) {
            return;
        }
        String one = Messages.get("halftime-participant-one", "%count% participant");
        String many = Messages.get("halftime-participant-many", "%count% participants");
        int participants = getParticipantCount();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!scores.has(player.getUniqueId())) {
                continue;
            }
            int rank = getPlayerRank(player.getUniqueId());
            if (rank <= 0) {
                continue;
            }
            Texte.send(player, EndLines.halftime(template, participants, rank, one, many));
            playSound(player, "halftime");
        }
    }

    private void finishTournament() {
        // Supprimer toutes les bossbars individuelles
        hideAllBossBars();

        List<Entry<UUID, Double>> ranking = sortedRanking();
        // Même seuil de participation que processRewards
        double threshold = ranking.size() >= 3 ? ranking.get(2).getValue() * SHFastTournament.participationThreshold() : 0;
        Map<UUID, String> tiers = new HashMap<>();
        for (int i = 0; i < ranking.size(); i++) {
            tiers.put(ranking.get(i).getKey(), Ranking.tier(i + 1, ranking.get(i).getValue(), threshold));
        }
        playEndSounds(tiers);
        if (ranking.isEmpty()) {
            Texte.broadcast(Messages.get("no-winner", "Personne n'a participé à ce tournoi"));
            SHFastTournament.getInstance().getTournamentManager().setActiveTournament(null);
            return;
        }
        StringBuilder resultsBuilder = new StringBuilder();
        for (int i = 0; i < Math.min(3, ranking.size()); i++) {
            Entry<UUID, Double> entry = ranking.get(i);
            int rank = i + 1;
            if (rank == 1) {
                SHFastTournament.getInstance()
                    .getWinsManager()
                    .addWin(entry.getKey());
            }
            int scoreDisplay = (int) Math.round(entry.getValue());
            String resultLine = Messages.get("results", "&7(&e#%place%&7) &e%player% &7- %points% %points-name%");
            resultLine = resultLine.replace("%place%", String.valueOf(rank))
                .replace("%player%", nameOf(entry.getKey()))
                .replace("%points%", String.valueOf(scoreDisplay))
                .replace("%points-name%", tournament.getPointsName());
            resultsBuilder.append(resultLine).append("\n");
        }
        String resultsStr = resultsBuilder.toString();
        List<String> endMessages = Messages.getList("tournament-end");
        for (String line : endMessages) {
            String msg = line.replace("%event-name%", tournament.getDisplayName())
                .replace("%results%", resultsStr);
            Texte.broadcast(msg);
        }
        processRewards(ranking);
        sendPersonalLines(ranking, threshold, saveRecords(ranking));
        String noParticipation = Messages.get("no-participation", "Vous n'avez pas participé à ce mini tournoi");
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!scores.has(player.getUniqueId())) {
                Texte.send(player, noParticipation);
            }
        }
        SHFastTournament.getInstance().getTournamentManager().setActiveTournament(null);
    }

    /**
     * Garde le score de chaque participant (connecté ou non) comme record à ce tournoi s'il bat le précédent, et rend ce que
     * chacun a obtenu. Les records restent à ce serveur : avec SHNetwork, c'est le meneur qui conclut et rien n'est gardé ici.
     */
    private Map<UUID, RecordBook.Outcome> saveRecords(List<Entry<UUID, Double>> ranking) {
        RecordBook book = SHFastTournament.getInstance().getRecordBook();
        Map<UUID, RecordBook.Outcome> outcomes = new HashMap<>();
        for (Entry<UUID, Double> entry : ranking) {
            long points = Math.round(entry.getValue());
            if (points > 0) {
                outcomes.put(entry.getKey(), book.submit(entry.getKey(), tournament.getId(), points));
            }
        }
        // Écriture du fichier hors du fil principal
        Bukkit.getScheduler().runTaskAsynchronously(SHFastTournament.getInstance(), book::save);
        return outcomes;
    }

    /**
     * Après les récompenses, pour chaque participant connecté : sa place s'il est hors du podium et récompensé (le podium
     * se lit dans le classement), puis une seule ligne sur son record à ce tournoi.
     */
    private void sendPersonalLines(List<Entry<UUID, Double>> ranking, double participationThreshold, Map<UUID, RecordBook.Outcome> outcomes) {
        EndLines.RecordTexts texts = new EndLines.RecordTexts(Messages.get("record-new"), Messages.get("record-first"), Messages.get("record-current"));
        String placeTemplate = Messages.get("personal-place");
        String eventName = Texte.plain(tournament.getDisplayName());
        for (int i = 0; i < ranking.size(); i++) {
            Entry<UUID, Double> entry = ranking.get(i);
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            int rank = i + 1;
            long points = Math.round(entry.getValue());
            if (rank > 3 && entry.getValue() >= participationThreshold && !placeTemplate.isBlank()) {
                Texte.send(player, EndLines.place(placeTemplate, rank, points, tournament.getPointsName()));
            }
            RecordBook.Outcome outcome = outcomes.get(entry.getKey());
            if (outcome != null) {
                String line = EndLines.record(outcome, points, tournament.getPointsName(), eventName, texts);
                if (!line.isEmpty()) {
                    Texte.send(player, line);
                }
            }
        }
    }

    /**
     * Tournoi partagé : annonce la fin telle que le meneur l'a publiée (classement complet, du premier au dernier).
     * Mêmes textes et même ordre que la fin d'un tournoi local ; les récompenses sont données par le meneur.
     */
    void showEnd(List<Result> ranking) {
        // Supprimer toutes les bossbars individuelles
        hideAllBossBars();

        Map<UUID, String> tiers = new HashMap<>();
        for (Result entry : ranking) {
            tiers.put(entry.uuid(), entry.tier() == null ? TournamentDatabase.NO_TIER : entry.tier());
        }
        playEndSounds(tiers);
        if (ranking.isEmpty()) {
            Texte.broadcast(Messages.get("no-winner", "Personne n'a participé à ce tournoi"));
            return;
        }
        StringBuilder resultsBuilder = new StringBuilder();
        for (int i = 0; i < Math.min(3, ranking.size()); i++) {
            Result entry = ranking.get(i);
            int scoreDisplay = (int) Math.round(entry.score());
            String resultLine = Messages.get("results", "&7(&e#%place%&7) &e%player% &7- %points% %points-name%");
            resultLine = resultLine.replace("%place%", String.valueOf(entry.place()))
                .replace("%player%", entry.name())
                .replace("%points%", String.valueOf(scoreDisplay))
                .replace("%points-name%", tournament.getPointsName());
            resultsBuilder.append(resultLine).append("\n");
        }
        String resultsStr = resultsBuilder.toString();
        for (String line : Messages.getList("tournament-end")) {
            String msg = line.replace("%event-name%", tournament.getDisplayName())
                .replace("%results%", resultsStr);
            Texte.broadcast(msg);
        }
        // Message personnel pour les joueurs hors top3 qui reçoivent une récompense
        Set<UUID> participants = new HashSet<>();
        for (Result entry : ranking) {
            participants.add(entry.uuid());
            if (entry.place() <= 3 || !"participation".equals(entry.tier())) {
                continue;
            }
            Player player = Bukkit.getPlayer(entry.uuid());
            if (player == null) {
                continue;
            }
            String placeTemplate = Messages.get("personal-place");
            if (!placeTemplate.isBlank()) {
                Texte.send(player, EndLines.place(placeTemplate, entry.place(), Math.round(entry.score()), tournament.getPointsName()));
            }
        }
        String noParticipation = Messages.get("no-participation", "Vous n'avez pas participé à ce mini tournoi");
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!participants.contains(player.getUniqueId())) {
                Texte.send(player, noParticipation);
            }
        }
    }

    private void processRewards(List<Entry<UUID, Double>> ranking) {
        FileConfiguration config = SHFastTournament.getInstance().getConfig();
        // Calculer le seuil de récompense de participation
        double participationThreshold = 0;
        if (ranking.size() >= 3) {
            participationThreshold = ranking.get(2).getValue() * SHFastTournament.participationThreshold();
        }

        for (int i = 0; i < ranking.size(); i++) {
            Entry<UUID, Double> entry = ranking.get(i);
            int rank = i + 1;
            String playerName = nameOf(entry.getKey());
            List<String> commands = null;

            if (rank == 1) {
                commands = config.getStringList("settings.rewards.top1");
            } else if (rank == 2) {
                commands = config.getStringList("settings.rewards.top2");
            } else if (rank == 3) {
                commands = config.getStringList("settings.rewards.top3");
            } else {
                // Pour la récompense de participation, on vérifie que le joueur a atteint le seuil
                if (entry.getValue() < participationThreshold) {
                    continue;
                }
                commands = config.getStringList("settings.rewards.participation");
            }

            if (commands != null && !commands.isEmpty()) {
                boolean dispatched = false;
                boolean failed = false;
                for (String originalCmd : commands) {
                    String cmd = originalCmd.trim().replace("%player%", playerName);
                    if (!cmd.isEmpty()) {
                        try {
                            if (Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd)) {
                                dispatched = true;
                            } else {
                                failed = true;
                                SHFastTournament.getInstance().getLogger().warning("Commande de récompense refusée '" + cmd + "'");
                            }
                        } catch (RuntimeException e) {
                            // Une commande en échec ne doit pas priver les autres joueurs de leurs récompenses
                            failed = true;
                            SHFastTournament.getInstance().getLogger().warning("Commande de récompense en échec '" + cmd + "' : " + e.getMessage());
                        }
                    }
                }
                if (dispatched && !failed) {
                    try {
                        logReward(config, playerName, rank);
                    } catch (RuntimeException e) {
                        SHFastTournament.getInstance().getLogger().warning("Log de récompense impossible pour " + playerName + " : " + e.getMessage());
                    }
                }
            }
        }
    }

    /** Écrit dans SHLogs la récompense d'un joueur, une fois toutes ses commandes exécutées. */
    private void logReward(FileConfiguration config, String playerName, int rank) {
        logReward(tournament, config, playerName, rank);
    }

    /** Écrit dans SHLogs la récompense d'un joueur de ce tournoi (aussi utilisé par le meneur d'un tournoi partagé). */
    static void logReward(Tournament tournament, FileConfiguration config, String playerName, int rank) {
        String tier = rank <= 3 ? "top" + rank : "participation";
        String file = config.getString("settings.log.file", "recompenses");
        String format = config.getString("settings.log.format",
            "%player% -> reçoit la récompense du tournoi %tournament% (place %place% : %reward%)");
        String reward = config.getString("settings.log.rewards." + tier, tier);
        String tournamentName = Texte.plain(tournament.getDisplayName());
        ActionLog.write(SHFastTournament.getInstance(), file, format
            .replace("%player%", playerName)
            .replace("%tournament%", tournamentName)
            .replace("%place%", String.valueOf(rank))
            .replace("%reward%", reward));
    }

    /** Pseudo d'un participant : celui noté à son premier point, sinon celui de son profil, sinon son uuid. */
    String nameOf(UUID playerId) {
        String known = scores.nameOf(playerId);
        if (known != null) {
            return known;
        }
        Player online = Bukkit.getPlayer(playerId);
        if (online != null) {
            return online.getName();
        }
        String name = Bukkit.getOfflinePlayer(playerId).getName();
        return (name != null && !name.isEmpty()) ? name : playerId.toString();
    }

    public void stopTournament() {
        closed = true;
        cancel();
        hideAllBossBars();
        runEndCommands();
    }
}
