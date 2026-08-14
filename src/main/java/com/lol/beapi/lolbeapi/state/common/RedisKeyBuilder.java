package com.lol.beapi.lolbeapi.state.common;

import java.util.UUID;

public final class RedisKeyBuilder {

    private RedisKeyBuilder() {
    }

    private static final String P = "lol:";

    public static String refreshToken(String tokenHash) {
        return P + "refresh:" + tokenHash;
    }

    public static String refreshUser(UUID userId) {
        return P + "refresh:user:" + userId;
    }

    public static String signupUsed(String jti) {
        return P + "signup:used:" + jti;
    }

    public static String room(UUID roomId) {
        return P + "room:" + roomId;
    }

    public static String roomActive() {
        return P + "room:active";
    }

    public static String roomPlayers(UUID roomId) {
        return P + "room:" + roomId + ":players";
    }

    public static String roomUserActive(UUID userId) {
        return P + "room:userActive:" + userId;
    }

    public static String roomListVersion() {
        return P + "room:listVersion";
    }

    public static String roomKicks(UUID roomId) {
        return P + "room:" + roomId + ":kicks";
    }

    public static String roomHostHistory(UUID roomId) {
        return P + "room:" + roomId + ":hostHistory";
    }

    public static String roomActivePlayers(UUID roomId) {
        return P + "room:" + roomId + ":activePlayers";
    }

    public static String game(UUID gameId) {
        return P + "game:" + gameId;
    }

    public static String gameActive() {
        return P + "game:active";
    }

    public static String gameDue() { return P + "game:due"; }

    public static String gamePlayers(UUID gameId) {
        return P + "game:" + gameId + ":players";
    }

    public static String shopSubmitted(UUID gameId) {
        return P + "game:" + gameId + ":shopSubmitted";
    }

    public static String banSubmitted(UUID gameId) {
        return P + "game:" + gameId + ":banSubmitted";
    }

    public static String pickSubmitted(UUID gameId) {
        return P + "game:" + gameId + ":pickSubmitted";
    }

    public static String bans(UUID gameId) {
        return P + "game:" + gameId + ":bans";
    }

    public static String picks(UUID gameId) {
        return P + "game:" + gameId + ":picks";
    }

    public static String itemPurchases(UUID gameId) {
        return P + "game:" + gameId + ":itemPurchases";
    }

    public static String spellPurchases(UUID gameId) {
        return P + "game:" + gameId + ":spellPurchases";
    }

    public static String itemUsages(UUID gameId) {
        return P + "game:" + gameId + ":itemUsages";
    }

    public static String spellUsages(UUID gameId) {
        return P + "game:" + gameId + ":spellUsages";
    }

    public static String effects(UUID gameId) {
        return P + "game:" + gameId + ":effects";
    }

    public static String wsUserSession(UUID userId) {
        return P + "ws:userSession:" + userId;
    }

    public static String wsSessionUser(String sessionId) {
        return P + "ws:sessionUser:" + sessionId;
    }

    public static String roomDirty() { return P + "room:dirty"; }

    public static final String STOMP_BRIDGE_CHANNEL = P + "stomp-bridge";
}
