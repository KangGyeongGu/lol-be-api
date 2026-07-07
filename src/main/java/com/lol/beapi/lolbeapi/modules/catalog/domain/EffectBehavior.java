package com.lol.beapi.lolbeapi.modules.catalog.domain;

public enum EffectBehavior {

    SHIELD,
    CLEANSE,
    TIMED;

    private static final String ICON_SHIELD = "shield";
    private static final String ICON_CLEANSE = "cleanse";

    public static EffectBehavior fromIconKey(String iconKey) {
        if (ICON_SHIELD.equals(iconKey)) {
            return SHIELD;
        }

        if (ICON_CLEANSE.equals(iconKey)) {
            return CLEANSE;
        }

        return TIMED;
    }
}
