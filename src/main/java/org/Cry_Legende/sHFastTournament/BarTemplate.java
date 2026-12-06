package org.Cry_Legende.sHFastTournament;

import java.util.ArrayList;
import java.util.List;

/**
 * Texte de la boss bar ou de l'action bar (messages.yml), découpé une seule fois en morceaux fixes et en variables :
 * le remplir pour un joueur n'est plus qu'une concaténation, et les variables que le texte n'emploie pas ne sont pas calculées.
 * Variables : %event-name% %time% %points% %points-name% %rank% %participants%.
 */
final class BarTemplate {

    enum Slot {
        EVENT_NAME("%event-name%"), TIME("%time%"), POINTS("%points%"), POINTS_NAME("%points-name%"), RANK("%rank%"), PARTICIPANTS("%participants%");

        private final String token;

        Slot(String token) {
            this.token = token;
        }
    }

    // Chaque morceau est un String (texte fixe) ou un Slot
    private final Object[] parts;
    private final boolean[] used = new boolean[Slot.values().length];

    private BarTemplate(List<Object> parts) {
        this.parts = parts.toArray();
        for (Object part : parts) {
            if (part instanceof Slot slot) {
                used[slot.ordinal()] = true;
            }
        }
    }

    static BarTemplate parse(String template) {
        List<Object> parts = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        int i = 0;
        while (i < template.length()) {
            Slot found = null;
            if (template.charAt(i) == '%') {
                for (Slot slot : Slot.values()) {
                    if (template.startsWith(slot.token, i)) {
                        found = slot;
                        break;
                    }
                }
            }
            if (found == null) {
                literal.append(template.charAt(i++));
                continue;
            }
            if (!literal.isEmpty()) {
                parts.add(literal.toString());
                literal.setLength(0);
            }
            parts.add(found);
            i += found.token.length();
        }
        if (!literal.isEmpty()) {
            parts.add(literal.toString());
        }
        return new BarTemplate(parts);
    }

    /** Vrai si le texte emploie cette variable. */
    boolean uses(Slot slot) {
        return used[slot.ordinal()];
    }

    /** Le texte rempli ; {@code values} suit l'ordre de {@link Slot} (une valeur nulle laisse la variable telle quelle). */
    String render(String[] values) {
        StringBuilder out = new StringBuilder(64);
        for (Object part : parts) {
            if (part instanceof Slot slot) {
                String value = values[slot.ordinal()];
                out.append(value != null ? value : slot.token);
            } else {
                out.append((String) part);
            }
        }
        return out.toString();
    }
}
