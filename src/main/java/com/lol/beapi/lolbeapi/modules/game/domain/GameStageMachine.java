package com.lol.beapi.lolbeapi.modules.game.domain;

import java.util.EnumMap;
import java.util.Map;

public final class GameStageMachine {

    private static final Map<GameType, Map<GameStage, GameStage>> TRANSITIONS;

    static {
        Map<GameStage, GameStage> normal = new EnumMap<>(GameStage.class);
        normal.put(GameStage.LOBBY, GameStage.PLAY);
        normal.put(GameStage.PLAY, GameStage.FINISHED);

        Map<GameStage, GameStage> ranked = new EnumMap<>(GameStage.class);
        ranked.put(GameStage.LOBBY, GameStage.BAN);
        ranked.put(GameStage.BAN, GameStage.PICK);
        ranked.put(GameStage.PICK, GameStage.SHOP);
        ranked.put(GameStage.SHOP, GameStage.PLAY);
        ranked.put(GameStage.PLAY, GameStage.FINISHED);

        Map<GameType, Map<GameStage, GameStage>> table = new EnumMap<>(GameType.class);
        table.put(GameType.NORMAL, normal);
        table.put(GameType.RANKED, ranked);
        TRANSITIONS = table;
    }

    private GameStageMachine() {
    }

    public static GameStage nextStage(GameType type, GameStage currentStage) {
        return TRANSITIONS.getOrDefault(type, Map.of()).get(currentStage);
    }
}
