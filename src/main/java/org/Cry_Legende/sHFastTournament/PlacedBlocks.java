package org.Cry_Legende.sHFastTournament;

import org.bukkit.block.Block;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les blocs posés pendant un tournoi BLOCK_BREAK : les casser ne rapporte rien (boucle pose et casse, minerai au Toucher de
 * soie). Un bloc poussé par un piston, ou qui tombe (sable, gravier), reste suivi là où il s'arrête. Utilisable depuis le fil
 * de chaque région.
 */
final class PlacedBlocks {

    /** Position d'un bloc, indépendante de l'objet Block (qui ne doit pas être conservé). */
    record Key(UUID world, int x, int y, int z) {
        static Key of(Block block) {
            return new Key(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    private final Set<Key> blocks = ConcurrentHashMap.newKeySet();
    // Blocs posés qui sont en train de tomber, par l'uuid de leur entité
    private final Set<UUID> falling = ConcurrentHashMap.newKeySet();

    void add(Key block) {
        blocks.add(block);
    }

    /** Vrai si le bloc avait été posé pendant le tournoi ; il est oublié dans la foulée. */
    boolean remove(Key block) {
        return blocks.remove(block);
    }

    boolean isEmpty() {
        return blocks.isEmpty();
    }

    /** Un bloc se détache et tombe : s'il avait été posé, son entité est suivie jusqu'à ce qu'elle se pose. */
    void falls(Key from, UUID entity) {
        if (blocks.remove(from)) {
            falling.add(entity);
        }
    }

    /** Un bloc qui tombait se pose ici. */
    void lands(Key at, UUID entity) {
        if (falling.remove(entity)) {
            blocks.add(at);
        }
    }
}
