package com.lol.beapi.lolbeapi.modules.judge.service;

import com.lol.beapi.lolbeapi.common.event.EventPublisher;
import com.lol.beapi.lolbeapi.common.event.EventType;
import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.modules.catalog.domain.Algorithm;
import com.lol.beapi.lolbeapi.modules.catalog.repository.AlgorithmRepository;
import com.lol.beapi.lolbeapi.modules.game.domain.GameStage;
import com.lol.beapi.lolbeapi.modules.judge.client.JudgeClient;
import com.lol.beapi.lolbeapi.modules.judge.client.JudgeRequestMessage;
import com.lol.beapi.lolbeapi.modules.judge.client.JudgeResultMessage;
import com.lol.beapi.lolbeapi.modules.judge.client.StubJudgeResultEvent;
import com.lol.beapi.lolbeapi.modules.judge.config.JudgeProperties;
import com.lol.beapi.lolbeapi.modules.judge.domain.JudgeStatus;
import com.lol.beapi.lolbeapi.modules.judge.domain.Submission;
import com.lol.beapi.lolbeapi.modules.judge.repository.SubmissionRepository;
import com.lol.beapi.lolbeapi.modules.judge.web.response.JudgeResultPayload;
import com.lol.beapi.lolbeapi.modules.judge.web.response.SubmitAcceptedResponse;
import com.lol.beapi.lolbeapi.modules.user.domain.Language;
import com.lol.beapi.lolbeapi.state.game.dto.GameState;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubmissionService {

    private static final int DEFAULT_TIME_LIMIT_MS = 2000;
    private static final int DEFAULT_MEMORY_LIMIT_KB = 262144;
    private static final String QUEUE_JUDGE_RESULT = "/queue/judge-result";

    private final GameStateStore gameStateStore;
    private final AlgorithmRepository algorithmRepository;
    private final SubmissionRepository submissionRepository;
    private final JudgeClient judgeClient;
    private final EventPublisher eventPublisher;
    private final JudgeProperties judgeProperties;

    /**
     * 코드 제출
     */
    public SubmitAcceptedResponse submit(UUID gameId, UUID userId, Language language, String sourceCode) {
        GameState game = gameStateStore.getGame(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.GAME_NOT_FOUND));
        if (!GameStage.PLAY.name().equals(game.stage())) {
            throw new BusinessException(ErrorCode.GAME_NOT_IN_PLAY);
        }
        gameStateStore.getGamePlayer(gameId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_GAME_PARTICIPANT));

        UUID problemId = game.finalPickedAlgorithmId();
        Algorithm problem = problemId == null ? null
                : algorithmRepository.findById(problemId).orElse(null);
        int timeLimitMs = problem != null ? problem.getTimeLimitMs() : DEFAULT_TIME_LIMIT_MS;
        int memoryLimitKb = problem != null ? problem.getMemoryLimitKb() : DEFAULT_MEMORY_LIMIT_KB;

        Instant now = Instant.now();
        int elapsedMs = (int) Math.max(0L,
                Duration.between(game.stageStartedAt(), now).toMillis());

        judgeClient.send(new JudgeRequestMessage(
                gameId, userId, problemId, language.name(), sourceCode,
                timeLimitMs, memoryLimitKb, now, elapsedMs));

        return new SubmitAcceptedResponse(true, now, elapsedMs);
    }

    /**
     * 채점 결과 콜백
     */
    @Transactional
    public void handleJudgeResult(String providedSecret, JudgeResultMessage message) {
        verifyJudgeSecret(providedSecret);
        persistAndNotify(message);
    }

    /** 서버↔서버 콜백 검증 */
    private void verifyJudgeSecret(String provided) {
        String expected = judgeProperties.callbackSecret();
        if (expected == null || !expected.equals(provided)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않은 채점 콜백 시크릿입니다.");
        }
    }

    /** stub 채점기 결과 처리 — 채점서버 없는 환경에서 {@link #handleJudgeResult}와 동일하게 동작합니다. */
    @EventListener
    @Transactional
    public void onStubResult(StubJudgeResultEvent event) {
        persistAndNotify(event.message());
    }

    private void persistAndNotify(JudgeResultMessage message) {
        Submission submission = Submission.of(
                message.gameId(), message.userId(), Language.valueOf(message.language()), message.sourceCode(),
                message.submittedAt(), message.submittedElapsedMs(),
                message.execTimeMs(), message.memoryKb(), JudgeStatus.valueOf(message.judgeStatus()),
                message.testcaseResults());
        submissionRepository.save(submission);

        eventPublisher.sendToUser(
                message.userId().toString(), QUEUE_JUDGE_RESULT, EventType.JUDGE_RESULT,
                JudgeResultPayload.from(submission, message.gameId().toString()));

        log.info("Judge result persisted: gameId={}, userId={}, status={}",
                message.gameId(), message.userId(), message.judgeStatus());
    }
}
