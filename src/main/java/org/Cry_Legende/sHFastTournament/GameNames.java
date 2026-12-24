package org.Cry_Legende.sHFastTournament;

import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.EntityType;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Cherche dans le jeu les noms écrits dans « objective » et « blacklist » : un bloc, un objet ou une créature selon le type du
 * tournoi, ou une famille du jeu (« #logs », toutes les bûches), qui suit d'elle-même les nouveautés de Minecraft.
 */
final class GameNames implements Tournament.Names {

    @Override
    public Set<String> find(Kind kind, String name) {
        return switch (kind) {
            case BLOCK_BREAK, BLOCK_PLACE, CROPS_BREAK -> blocks(name);
            case KILL_ENTITY, MAKE_DAMAGE -> entities(name);
            case SMELT, CRAFT, ITEM_PICKUP -> items(name);
            // Ce qui se pêche est un objet, ou une créature avec un autre plugin
            case FISHING -> {
                Set<String> items = items(name);
                yield items.isEmpty() ? entities(name) : items;
            }
            // Ces types ne comparent pas ces noms à ceux du jeu
            case CUSTOM, PLACEHOLDER, JUMP, WALK, TAKE_DAMAGE, OTHER -> Set.of(name);
        };
    }

    private static Set<String> blocks(String name) {
        if (name.startsWith("#")) {
            return family(Tag.REGISTRY_BLOCKS, name, Material.class);
        }
        Material material = NomsJeu.materiau(name, null, null);
        return material != null && material.isBlock() ? Set.of(material.name()) : Set.of();
    }

    private static Set<String> items(String name) {
        if (name.startsWith("#")) {
            return family(Tag.REGISTRY_ITEMS, name, Material.class);
        }
        Material material = NomsJeu.materiau(name, null, null);
        return material != null && material.isItem() ? Set.of(material.name()) : Set.of();
    }

    private static Set<String> entities(String name) {
        if (name.startsWith("#")) {
            return family(Tag.REGISTRY_ENTITY_TYPES, name, EntityType.class);
        }
        EntityType type = NomsJeu.entite(name, null, null);
        return type != null ? Set.of(type.name()) : Set.of();
    }

    private static <T extends Enum<T> & Keyed> Set<String> family(String registry, String name, Class<T> type) {
        NamespacedKey key = NamespacedKey.fromString(name.substring(1).toLowerCase(Locale.ROOT));
        Tag<T> tag = key == null ? null : Bukkit.getTag(registry, key, type);
        return tag == null ? Set.of() : tag.getValues().stream().map(Enum::name).collect(Collectors.toUnmodifiableSet());
    }
}
