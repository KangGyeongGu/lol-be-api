package com.lol.beapi.lolbeapi.modules.catalog.web.response;

import com.lol.beapi.lolbeapi.modules.catalog.domain.Spell;

public record SpellSummaryResponse(
        String spellId,
        String name,
        String iconKey,
        String description,
        int durationSec,
        int price
) {
    public static SpellSummaryResponse from(Spell spell) {
        return new SpellSummaryResponse(
                spell.getId().toString(),
                spell.getName(),
                spell.getIconKey(),
                spell.getDescription(),
                spell.getDurationSec(),
                spell.getPrice()
        );
    }
}
