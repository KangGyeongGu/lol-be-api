package com.lol.beapi.lolbeapi.modules.judge.client;

import com.lol.beapi.lolbeapi.modules.judge.domain.JudgeStatus;
import com.lol.beapi.lolbeapi.modules.judge.domain.TestcaseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Component
@RequiredArgsConstructor
public class StubJudgeClient implements JudgeClient {

    private final ApplicationEventPublisher eventPublisher;

    @Override
    public void send(JudgeRequestMessage request) {
        boolean solved = ThreadLocalRandom.current().nextDouble() < 0.85;
        int execTimeMs = solved
                ? randInRange(Math.max(1, request.timeLimitMs() / 10), (int) (request.timeLimitMs() * 0.9))
                : request.timeLimitMs();
        int memoryKb = randInRange(Math.max(1, request.memoryLimitKb() / 10), (int) (request.memoryLimitKb() * 0.9));
        String status = solved ? JudgeStatus.AC.name() : JudgeStatus.WA.name();

        List<TestcaseResult> testcases = List.of(new TestcaseResult(1, solved, execTimeMs, memoryKb, solved ? null : "틀렸습니다."));

        JudgeResultMessage result = new JudgeResultMessage(
                request.gameId(), request.userId(), request.language(), request.sourceCode(),
                request.submittedAt(), request.submittedElapsedMs(),
                status, execTimeMs, memoryKb, testcases);

        log.debug("Stub judge produced result: gameId={}, userId={}, status={}", request.gameId(), request.userId(), status);
        eventPublisher.publishEvent(new StubJudgeResultEvent(result));
    }

    private int randInRange(int lowerBound, int upperBound) {
        if (upperBound <= lowerBound) {
            return lowerBound;
        }
        return ThreadLocalRandom.current().nextInt(lowerBound, upperBound);
    }
}
