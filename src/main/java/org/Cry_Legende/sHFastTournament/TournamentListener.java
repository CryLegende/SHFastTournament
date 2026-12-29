package org.Cry_Legende.sHFastTournament;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Damageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Compte les points du tournoi en cours. Les événements arrivent depuis le thread de chaque région : rien ici ne garde d'état
 * hors de l'{@link ActiveTournament}, dont les collections sont concurrentes. Chaque écouteur sort dès que le tournoi en cours
 * n'est pas d'un type qui l'intéresse (une comparaison d'énumération).
 */
public class TournamentListener implements Listener {

    private final SHFastTournament plugin;
    private final TournamentManager manager;

    TournamentListener(SHFastTournament plugin) {
        this.plugin = plugin;
        this.manager = plugin.getTournamentManager();
    }

    /** Le tournoi en cours s'il est de ce type, sinon null. */
    private ActiveTournament running(Kind kind) {
        ActiveTournament active = manager.getActiveTournament();
        return active != null && active.kind() == kind ? active : null;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        ActiveTournament active = manager.getActiveTournament();
        if (active == null) return;
        Player player = event.getPlayer();

        // La BossBar de la session précédente est orpheline après une reconnexion : on en crée une neuve
        active.attachBossBar(player);

        int delaySeconds = Math.max(0, plugin.getConfig().getInt("settings.join-message-delay", 3));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            // Reparti, ou déjà revenu sous un autre objet : cette connexion-là aura sa propre annonce
            if (Bukkit.getPlayer(player.getUniqueId()) != player) return;
            ActiveTournament current = manager.getActiveTournament();
            // Le tournoi peut s'être terminé pendant le délai
            if (current != active) return;
            current.sendJoinAnnouncement(player);
        }, delaySeconds * 20L);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        ActiveTournament active = manager.getActiveTournament();
        if (active == null) return;
        active.detachBossBar(event.getPlayer());
        active.jumpFilter().forget(event.getPlayer().getUniqueId());
        active.stepFilter().forget(event.getPlayer().getUniqueId());
    }

    /** Casse de blocs (BLOCK_BREAK) et récolte de cultures mûres (CROPS_BREAK) : un seul écouteur pour l'événement le plus fréquent. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        ActiveTournament active = manager.getActiveTournament();
        if (active == null) return;
        Kind kind = active.kind();
        if (kind != Kind.BLOCK_BREAK && kind != Kind.CROPS_BREAK) return;
        Tournament tournament = active.getTournament();
        Player player = event.getPlayer();
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;
        Block block = event.getBlock();

        if (kind == Kind.BLOCK_BREAK) {
            // Bloc posé pendant le tournoi (bûche, pierre, minerai récupéré au Toucher de soie...) : ne compte pas
            if (active.placed().remove(PlacedBlocks.Key.of(block))) return;
        }
        if (tournament.ignorePluginBreaks() && isPluginBreak(event)) return;
        String blockType = block.getType().name();
        if (!tournament.acceptsObjective(blockType)) return;
        if (tournament.isBlacklisted(blockType)) return;
        if (kind == Kind.CROPS_BREAK) {
            // Seule une culture pleinement mûre compte
            BlockData data = block.getBlockData();
            if (!(data instanceof Ageable ageable) || ageable.getAge() != ageable.getMaximumAge()) return;
        }
        active.addScore(player, 1);
    }

    /**
     * Vrai pour un bloc cassé en plus par un plugin (zone d'une houe, arbre abattu d'un coup) et non par le coup du joueur.
     * Le jeu émet exactement {@link BlockBreakEvent} pour le coup d'un joueur ; un enchant de SHEnchants émet son propre type
     * (un {@link BlockBreakEvent} dérivé, {@code break-events: typed}), que SHEnchants reconnaît lui-même de cette façon.
     * Le plugin n'est pas une dépendance : seule la classe de l'événement est lue.
     */
    static boolean isPluginBreak(BlockBreakEvent event) {
        return event.getClass() != BlockBreakEvent.class;
    }

    /** Pose de blocs : compte en BLOCK_PLACE, et pendant un tournoi BLOCK_BREAK retient chaque bloc posé (le recasser ne rapportera rien). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        ActiveTournament active = manager.getActiveTournament();
        if (active == null) return;
        Kind kind = active.kind();
        if (kind == Kind.BLOCK_BREAK) {
            active.placed().add(PlacedBlocks.Key.of(event.getBlockPlaced()));
            return;
        }
        if (kind != Kind.BLOCK_PLACE || transformsBlock(event)) return;
        Tournament tournament = active.getTournament();
        Player player = event.getPlayer();
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;
        Block block = event.getBlock();
        String blockType = block.getType().name();
        if (!tournament.acceptsObjective(blockType)) return;
        if (tournament.isBlacklisted(blockType)) return;
        // Poser, casser et reposer au même endroit ne compte qu'une fois
        if (!active.firstPlacementAt(block)) return;
        active.addScore(player, 1);
    }

    /**
     * Le jeu annonce comme une pose ce qu'un outil fait d'un bloc déjà là : terre labourée à la houe, chemin à la pelle, bûche
     * écorcée à la hache, cuivre ciré… Une vraie pose a un bloc en main, ou remplit une case libre (graines, redstone).
     */
    private static boolean transformsBlock(BlockPlaceEvent event) {
        Material hand = event.getItemInHand().getType();
        if (hand.isBlock() && !hand.isAir()) return false;
        // Cacao replanté : la case contenait déjà un cacao, mais la fève en main est bien ce qui se pose
        return event.getBlockReplacedState().getType().isSolid()
                && event.getBlockPlaced().getBlockData().getPlacementMaterial() != hand;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        ActiveTournament active = running(Kind.BLOCK_BREAK);
        if (active == null) return;
        active.movePlaced(event.getBlocks(), event.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        ActiveTournament active = running(Kind.BLOCK_BREAK);
        if (active == null) return;
        active.movePlaced(event.getBlocks(), event.getDirection());
    }

    /** Un bloc de sable ou de gravier posé pendant le tournoi puis tombé reste un bloc posé, là où il s'arrête. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockFall(EntityChangeBlockEvent event) {
        ActiveTournament active = running(Kind.BLOCK_BREAK);
        if (active == null || !(event.getEntity() instanceof FallingBlock falling)) return;
        PlacedBlocks.Key block = PlacedBlocks.Key.of(event.getBlock());
        // Le même événement annonce le départ (la case se vide) et l'arrivée (la case prend le bloc)
        if (event.getTo() == falling.getBlockData().getMaterial()) {
            active.placed().lands(block, falling.getUniqueId());
        } else {
            active.placed().falls(block, falling.getUniqueId());
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        ActiveTournament active = running(Kind.KILL_ENTITY);
        if (active == null) return;
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        Tournament tournament = active.getTournament();
        if (tournament.isWorldBlacklisted(killer.getWorld().getName())) return;
        String entityType = event.getEntity().getType().name();
        if (!tournament.acceptsObjective(entityType)) return;
        if (tournament.isBlacklisted(entityType)) return;
        // Une pile WildStacker tuée d'un coup (Boucher, gros dégâts) : 1 point, ou un par créature morte avec
        // settings.kills.count-stacks
        active.addScore(killer, plugin.countStacks() ? StackKills.deaths(event.getEntity()) : 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerFish(PlayerFishEvent event) {
        ActiveTournament active = running(Kind.FISHING);
        if (active == null) return;
        if (event.getState() == PlayerFishEvent.State.FISHING) {
            speedUpHook(active.getTournament(), event);
            return;
        }
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Entity caught = event.getCaught();
        if (caught == null) return;
        Tournament tournament = active.getTournament();
        Player player = event.getPlayer();
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;

        String caughtType = caught instanceof org.bukkit.entity.Item item
            ? item.getItemStack().getType().name()
            : caught.getType().name();
        if (!tournament.acceptsObjective(caughtType)) return;
        if (tournament.isBlacklisted(caughtType)) return;
        active.addScore(player, 1);
    }

    /**
     * Le lancer d'une canne pendant un tournoi de pêche : l'attente du poisson est multipliée par le facteur du tournoi
     * ({@code wait-multiplier}). Les bornes sont celles que le jeu et les autres plugins ont déjà réglées à ce moment, et le
     * facteur porte sur ce qui reste une fois l'Appât retranché. Rien n'est gardé : le crochet suivant repart des valeurs du jeu.
     */
    private void speedUpHook(Tournament tournament, PlayerFishEvent event) {
        double factor = tournament.waitMultiplier();
        if (factor == 1.0) return;
        Player player = event.getPlayer();
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;
        FishHook hook = event.getHook();
        int[] wait = FishingSpeed.scale(hook.getMinWaitTime(), hook.getMaxWaitTime(), lureTicks(player, event.getHand(), hook), factor);
        hook.setWaitTime(wait[0], wait[1]);
    }

    /** Ce que l'Appât de la canne lancée va retirer à l'attente, en ticks. */
    private static int lureTicks(Player player, EquipmentSlot hand, FishHook hook) {
        if (!hook.getApplyLure()) return 0;
        ItemStack rod = player.getInventory().getItem(hand != null ? hand : EquipmentSlot.HAND);
        return FishingSpeed.LURE_TICKS * rod.getEnchantmentLevel(Enchantment.LURE);
    }

    /**
     * Un coup de joueur sur une cible. Au niveau MONITOR le jeu n'a pas encore retiré la vie : la santé de la cible est celle
     * d'avant le coup, ce qui permet le plafond {@code settings.damage.cap-to-health} (points = vie réellement retirée).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        ActiveTournament active = running(Kind.MAKE_DAMAGE);
        if (active == null) return;
        if (!(event.getDamager() instanceof Player player)) return;

        Tournament tournament = active.getTournament();
        String entityType = event.getEntity().getType().name();
        if (!tournament.acceptsObjective(entityType)) return;
        if (tournament.isBlacklisted(entityType)) return;
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;

        if (!plugin.capDamageToHealth()) {
            active.addScore(player, event.getDamage());
            return;
        }
        // Sans vie (cadre, wagonnet, bateau) rien n'est retiré : rien ne compte
        if (!(event.getEntity() instanceof Damageable victim)) return;
        double points = DamageScore.capped(event.getFinalDamage(), victim.getHealth());
        if (points > 0) {
            active.addScore(player, points);
        }
    }

    /** La vie perdue par un joueur, jamais plus que celle qui lui restait : /suicide et /kill annoncent des dégâts sans fin. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ActiveTournament active = running(Kind.TAKE_DAMAGE);
        if (active == null) return;
        if (active.getTournament().isWorldBlacklisted(player.getWorld().getName())) return;
        double points = DamageScore.capped(event.getFinalDamage(), player.getHealth());
        if (points > 0) {
            active.addScore(player, points);
        }
    }

    /**
     * Seuls les vrais sauts comptent : l'événement de saut de Paper (le joueur quitte le sol vers le haut)
     * et non toute montée de 0,4 bloc, que font aussi les escaliers, les dalles et le vol.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJump(PlayerJumpEvent event) {
        ActiveTournament active = running(Kind.JUMP);
        if (active == null) return;
        Player player = event.getPlayer();
        if (active.getTournament().isWorldBlacklisted(player.getWorld().getName())) return;

        JumpSettings jump = plugin.jumpSettings();
        if (!countsAsJump(player, event.getFrom(), event.getTo(), jump)) return;
        if (!active.jumpFilter().tryCount(player.getUniqueId(), System.currentTimeMillis(), jump.minIntervalMillis())) return;
        active.addScore(player, 1);
    }

    private static boolean countsAsJump(Player player, Location from, Location to, JumpSettings jump) {
        if (!jump.gameModes().contains(player.getGameMode().name())) return false;
        // Vol, planeur, monture, nage ou échelle : ce ne sont pas des sauts
        if (player.isFlying() || player.isGliding() || player.isInsideVehicle()
                || player.isSwimming() || player.isClimbing() || player.isInWater()) return false;

        PotionEffect boost = player.getPotionEffect(PotionEffectType.JUMP_BOOST);
        if (!JumpFilter.riseIsJump(to.getY() - from.getY(), jump.maxRise(), boost == null ? 0 : boost.getAmplifier() + 1)) return false;

        // Un client qui annonce un saut en l'air (vol sans autorisation) n'a rien sous les pieds
        return standsOnSolid(from);
    }

    /** Vrai si un bloc plein ou partiel touche le dessous des pieds (centre et quatre coins). */
    private static boolean standsOnSolid(Location feet) {
        World world = feet.getWorld();
        int y = (int) Math.floor(feet.getY() - 0.1);
        for (double dx : new double[]{-0.25, 0, 0.25}) {
            for (double dz : new double[]{-0.25, 0, 0.25}) {
                int x = (int) Math.floor(feet.getX() + dx);
                int z = (int) Math.floor(feet.getZ() + dz);
                if (!world.getBlockAt(x, y, z).isPassable()) return true;
            }
        }
        return false;
    }

    /**
     * Un point par bloc franchi à pied : ni en vol, ni en planeur, ni sur une monture ou dans un véhicule, ni porté par un
     * courant d'eau. Tourner sur place ne rapporte rien ({@link StepFilter}).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMoveForWalk(PlayerMoveEvent event) {
        // Événement très fréquent : on sort d'abord s'il n'y a pas de tournoi de ce type
        ActiveTournament active = running(Kind.WALK);
        if (active == null) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;
        Player player = event.getPlayer();
        if (player.isFlying() || player.isGliding() || player.isInsideVehicle() || player.isInWater()) return;
        if (active.getTournament().isWorldBlacklisted(player.getWorld().getName())) return;
        if (!active.stepFilter().tryCount(player.getUniqueId(), from.getBlockX(), from.getBlockY(), from.getBlockZ(),
                to.getBlockX(), to.getBlockY(), to.getBlockZ())) return;
        active.addScore(player, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ActiveTournament active = running(Kind.ITEM_PICKUP);
        if (active == null) return;
        Tournament tournament = active.getTournament();
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;
        // Jeter un objet puis le ramasser ne compte pas
        if (player.getUniqueId().equals(event.getItem().getThrower())) return;
        String itemType = event.getItem().getItemStack().getType().name();
        if (!tournament.acceptsObjective(itemType)) return;
        if (tournament.isBlacklisted(itemType)) return;
        active.addScore(player, 1);
    }

    @EventHandler
    public void onFurnaceExtract(FurnaceExtractEvent event) {
        ActiveTournament active = running(Kind.SMELT);
        if (active == null) return;
        Player player = event.getPlayer();
        Tournament tournament = active.getTournament();
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;

        String itemType = event.getItemType().name();
        if (!tournament.acceptsObjective(itemType)) return;
        if (tournament.isBlacklisted(itemType)) return;

        // Ajoute le score en fonction du nombre d'items extraits
        active.addScore(player, event.getItemAmount());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        ActiveTournament active = running(Kind.CRAFT);
        if (active == null) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        // L'événement part aussi pour un clic qui ne fabrique rien (objet incompatible au curseur, case de destination occupée, double clic)
        InventoryAction action = event.getAction();
        if (!CraftCount.crafts(action)) return;

        Tournament tournament = active.getTournament();
        if (tournament.isWorldBlacklisted(player.getWorld().getName())) return;
        ItemStack result = event.getCurrentItem();
        if (result == null || result.getType() == Material.AIR) return;

        String itemType = result.getType().name();
        if (!tournament.acceptsObjective(itemType)) return;
        if (tournament.isBlacklisted(itemType)) return;

        int amount;
        if (event.isShiftClick()) {
            amount = CraftCount.shiftAmount(matrixAmounts(event), result.getAmount(), capacity(player, result));
        } else if (action == InventoryAction.DROP_ALL_SLOT) {
            // Ctrl+Q : le jeu fabrique et jette tout ce que la grille permet
            amount = CraftCount.dropAllAmount(matrixAmounts(event), result.getAmount());
        } else {
            amount = result.getAmount();
        }
        if (amount > 0) {
            active.addScore(player, amount);
        }
    }

    private static int[] matrixAmounts(CraftItemEvent event) {
        ItemStack[] matrix = event.getInventory().getMatrix();
        int[] amounts = new int[matrix.length];
        for (int i = 0; i < matrix.length; i++) {
            ItemStack slot = matrix[i];
            amounts[i] = slot == null || slot.getType() == Material.AIR ? 0 : slot.getAmount();
        }
        return amounts;
    }

    /**
     * Objets du résultat que l'inventaire du joueur peut encore recevoir (un clic majuscule y range la fabrication ; un
     * inventaire plein ne fabrique, donc ne compte, rien).
     */
    private static int capacity(Player player, ItemStack result) {
        int capacity = 0;
        int maxStack = result.getMaxStackSize();
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.getType() == Material.AIR) {
                capacity += maxStack;
            } else if (slot.isSimilar(result)) {
                capacity += Math.max(0, maxStack - slot.getAmount());
            }
        }
        return capacity;
    }
}
