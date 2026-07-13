package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.modules.catalog.domain.Algorithm;
import com.lol.beapi.lolbeapi.modules.catalog.repository.AlgorithmRepository;
import com.lol.beapi.lolbeapi.modules.game.config.EloProperties;
import com.lol.beapi.lolbeapi.modules.game.config.GameProperties;
import com.lol.beapi.lolbeapi.modules.game.config.GameStageProperties;
import com.lol.beapi.lolbeapi.modules.game.domain.GamePlayer;
import com.lol.beapi.lolbeapi.modules.game.domain.GameResult;
import com.lol.beapi.lolbeapi.modules.game.domain.GameType;
import com.lol.beapi.lolbeapi.modules.game.repository.GamePlayerRepository;
import com.lol.beapi.lolbeapi.modules.judge.domain.JudgeStatus;
import com.lol.beapi.lolbeapi.modules.judge.domain.Submission;
import com.lol.beapi.lolbeapi.modules.judge.repository.SubmissionRepository;
import com.lol.beapi.lolbeapi.modules.user.domain.User;
import com.lol.beapi.lolbeapi.modules.user.repository.UserRepository;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

import static com.lol.beapi.lolbeapi.modules.game.event.GameEventData.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GameResultService {

    private static final int FINAL_SCORE_SCALE = 1_000_000;

    private final SubmissionRepository submissionRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final UserRepository userRepository;
    private final AlgorithmRepository algorithmRepository;
    private final GameStageProperties gameStageProperties;
    private final GameProperties gameProperties;
    private final EloProperties eloProperties;

    private record Best(Submission submission, double score) {
    }

    public List<GameFinishedResult> computeResults(GameState game) {
        UUID gameId = game.id();
        List<GamePlayer> players = gamePlayerRepository.findByGameId(gameId);
        if (players.isEmpty()) {
            return List.of();
        }

        int playerCount = players.size();
        boolean ranked = GameType.RANKED.name().equals(game.gameType());

        // 정규화 상한
        Algorithm problem = game.finalPickedAlgorithmId() == null
                ? null
                : algorithmRepository.findById(game.finalPickedAlgorithmId()).orElse(null);
        double rtLimitSec = problem != null
                ? problem.getTimeLimitMs() / 1000.0
                : 2.0;
        double memLimitKb = problem != null
                ? problem.getMemoryLimitKb()
                : 262144.0;
        double delayLimitSec = Math.max(1L, gameStageProperties.play());

        // (1) 대표 AC 제출 선정
        Map<UUID, Best> bestByUser = selectBestSubmissions(gameId, delayLimitSec, rtLimitSec, memLimitKb);
        Map<UUID, Integer> rankOf = rankPlayers(players, bestByUser);
        long winnerCount = rankOf.values().stream().filter(r -> r == 1).count();
        Map<UUID, Integer> scoreDeltaOf = ranked
                ? computeEloDeltas(players, rankOf)
                : Map.of();

        Map<UUID, User> userById = userRepository.findAllById(
                        players.stream().map(GamePlayer::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        ResultContext ctx = new ResultContext(
                ranked, playerCount, winnerCount, gameProperties.result().solvedBaseCoin(),
                bestByUser, rankOf, scoreDeltaOf, userById);

        List<GameFinishedResult> results = players.stream()
                .map(gp -> applyToPlayer(gp, ctx))
                .sorted(Comparator.comparingInt(GameFinishedResult::rankInGame))
                .toList();

        log.info("Game settled: gameId={}, mode={}, players={}, solved={}",
                gameId, ranked ? "RANKED" : "NORMAL", playerCount, bestByUser.size());
        return results;
    }

    private record ResultContext(
            boolean ranked, int playerCount, long winnerCount, int solvedBaseCoin,
            Map<UUID, Best> bestByUser, Map<UUID, Integer> rankOf,
            Map<UUID, Integer> scoreDeltaOf, Map<UUID, User> userById
    ) {
    }

    /**
     * AC 제출 결과 중 최저 가중점수(지연0.5/실행0.4/메모리0.1) 대표 제출 선정
     * */
    private Map<UUID, Best> selectBestSubmissions(UUID gameId, double delayLimitSec, double rtLimitSec, double memLimitKb) {
        Map<UUID, Best> bestByUser = new HashMap<>();
        for (Submission s : submissionRepository.findByGameIdAndJudgeStatus(gameId, JudgeStatus.AC)) {
            double normalizedDelay = normalize(s.getSubmittedElapsedMs() / 1000.0, delayLimitSec);
            double normalizedRuntime = normalize(s.getExecTimeMs() / 1000.0, rtLimitSec);
            double normalizedMemory = normalize(s.getMemoryKb(), memLimitKb);
            double score = eloProperties.weightDelay() * normalizedDelay
                    + eloProperties.weightRuntime() * normalizedRuntime
                    + eloProperties.weightMemory() * normalizedMemory;
            Best current = bestByUser.get(s.getUserId());
            if (current == null || score < current.score()) {
                bestByUser.put(s.getUserId(), new Best(s, score));
            }
        }
        return bestByUser;
    }

    private double normalize(double value, double max) {
        if (max <= 0) {
            return 1.0;
        }

        double ratio = value / max;
        if (ratio < 0) {
            return 0.0;
        }

        return Math.min(ratio, 1.0);
    }

    private Map<UUID, Integer> rankPlayers(List<GamePlayer> players, Map<UUID, Best> bestByUser) {
        List<Map.Entry<UUID, Best>> sorted = bestByUser.entrySet().stream()
                .sorted(Comparator
                        .<Map.Entry<UUID, Best>>comparingDouble(e -> e.getValue().score())
                        .thenComparing(e -> e.getValue().submission().getSubmittedAt())
                        .thenComparingInt(e -> e.getValue().submission().getExecTimeMs())
                        .thenComparingInt(e -> e.getValue().submission().getMemoryKb()))
                .toList();
        Map<UUID, Integer> rankOf = getUuidIntegerMap(players, bestByUser, sorted);
        return rankOf;
    }

    private static @NonNull Map<UUID, Integer> getUuidIntegerMap(List<GamePlayer> players, Map<UUID, Best> bestByUser, List<Map.Entry<UUID, Best>> sorted) {
        Map<UUID, Integer> rankOf = new HashMap<>();
        int rank = 0;
        double prevScore = Double.NaN;
        for (int i = 0; i < sorted.size(); i++) {
            double weightedScore = sorted.get(i).getValue().score();
            if (i == 0 || weightedScore != prevScore) {
                rank = i + 1;
                prevScore = weightedScore;
            }
            rankOf.put(sorted.get(i).getKey(), rank);
        }

        // 미해결자는 해결자 전원 다음 순위로 동률 배치
        // 전원 미해결이면 모두 공동 1위(= 무승부, DRAW) 처리
        int unsolvedRank = bestByUser.size() + 1;
        for (GamePlayer gp : players) {
            rankOf.putIfAbsent(gp.getUserId(), unsolvedRank);
        }
        return rankOf;
    }

    private Map<UUID, Integer> computeEloDeltas(List<GamePlayer> players, Map<UUID, Integer> rankOf) {
        int playerCount = players.size();
        int baseRating = eloProperties.baseRating();
        Map<UUID, Integer> scoreDeltaOf = new HashMap<>();
        for (GamePlayer subject : players) {
            double ratingI = subject.getScoreBefore() + baseRating;
            int rankI = rankOf.get(subject.getUserId());
            double expected = 0.0;
            double actual = 0.0;
            for (GamePlayer opponent : players) {
                if (opponent == subject) {
                    continue;
                }
                double ratingJ = opponent.getScoreBefore() + baseRating;
                expected += 1.0 / (1.0 + Math.pow(10, (ratingJ - ratingI) / 400.0));
                int rankJ = rankOf.get(opponent.getUserId());
                actual += rankI < rankJ ? 1.0 : (rankI == rankJ ? 0.5 : 0.0);
            }
            double rawDelta = playerCount > 1 ? kFactor(subject.getUserId()) * (actual - expected) / (playerCount - 1) : 0.0;
            int delta = (int) Math.round(rawDelta);
            scoreDeltaOf.put(subject.getUserId(), Math.max(eloProperties.scoreDeltaMin(),
                    Math.min(eloProperties.scoreDeltaMax(), delta)));
        }
        return scoreDeltaOf;
    }

    private int kFactor(UUID userId) {
        return gamePlayerRepository.countFinishedRankedGames(userId) < eloProperties.placementGameCount()
                ? eloProperties.kPlacement() : eloProperties.kStable();
    }

    private GameFinishedResult applyToPlayer(GamePlayer gp, ResultContext ctx) {
        UUID userId = gp.getUserId();
        User user = ctx.userById().get(userId);
        Best best = ctx.bestByUser().get(userId);
        boolean solved = best != null;
        int rankInGame = ctx.rankOf().get(userId);
        double weighted = solved ? best.score() : 1.0;
        int finalScoreValue = (int) Math.round(weighted * FINAL_SCORE_SCALE);

        int scoreDelta = ctx.ranked() ? ctx.scoreDeltaOf().getOrDefault(userId, 0) : 0;
        int coinDelta = (ctx.ranked() && solved)
                ? ctx.solvedBaseCoin() * ((ctx.playerCount() - rankInGame) + 1) : 0;
        GameResult result = rankInGame == 1
                ? (ctx.winnerCount() > 1 ? GameResult.DRAW : GameResult.WIN)
                : GameResult.LOSE;

        int coinBefore = gp.getCoinBefore() != null ? gp.getCoinBefore()
                : (user != null ? user.getCoin() : 0);
        int scoreAfter;
        if (user != null && ctx.ranked()) {
            if (scoreDelta != 0) {
                user.addScore(scoreDelta);
            }
            if (coinDelta > 0) {
                user.addCoin(coinDelta);
            }
            scoreAfter = user.getScore();
        } else {
            scoreAfter = user != null ? user.getScore() : gp.getScoreBefore();
        }

        gp.applyResult(scoreAfter, scoreDelta, finalScoreValue, rankInGame, solved, result, coinDelta);
        if (best != null) {
            best.submission().applyScore(finalScoreValue); // score_value = 성능 점수
        }

        return new GameFinishedResult(
                gp.getPlayerId() != null ? gp.getPlayerId() : userId,
                user != null ? user.getNickname() : "",
                result.name(), rankInGame, scoreDelta, coinBefore, coinDelta, scoreAfter, solved);
    }
}
