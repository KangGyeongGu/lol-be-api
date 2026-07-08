package com.lol.beapi.lolbeapi.modules.judge.domain;

import com.lol.beapi.lolbeapi.modules.user.domain.Language;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "submission")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "game_id", nullable = false)
    private UUID gameId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Language language;

    @Column(name = "source_code", nullable = false, columnDefinition = "TEXT")
    private String sourceCode;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "submitted_elapsed_ms", nullable = false)
    private Instant submittedElapsedMs;

    @Column(name = "exec_time_ms", nullable = false)
    private int execTimeMs;

    @Column(name = "memory_kb", nullable = false)
    private int memoryKb;

    @Enumerated(EnumType.STRING)
    @Column(name = "judge_status", nullable = false)
    private JudgeStatus judgeStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "judge_detail_json", columnDefinition = "jsonb")
    private List<TestcaseResult> testcaseResults;

    @Column(name = "score_value")
    private Integer scoreValue;

    @Builder(access = AccessLevel.PRIVATE)
    private Submission(UUID gameId, UUID userId, Language language, String sourceCode,
                       Instant submittedAt, Instant submittedElapsedMs, int execTimeMs, int memoryKb,
                       JudgeStatus judgeStatus, List<TestcaseResult> testcaseResults) {
        this.gameId = gameId;
        this.userId = userId;
        this.language = language;
        this.sourceCode = sourceCode;
        this.submittedAt = submittedAt;
        this.submittedElapsedMs = submittedElapsedMs;
        this.execTimeMs = execTimeMs;
        this.memoryKb = memoryKb;
        this.judgeStatus = judgeStatus;
        this.testcaseResults = testcaseResults;
    }

    public static Submission of(UUID gameId, UUID userId, Language language, String sourceCode,
                       Instant submittedAt, Instant submittedElapsedMs, int execTimeMs, int memoryKb,
                       JudgeStatus judgeStatus, List<TestcaseResult> testcaseResults) {
        return Submission.builder()
                .gameId(gameId)
                .userId(userId)
                .language(language)
                .sourceCode(sourceCode)
                .submittedAt(submittedAt)
                .submittedElapsedMs(submittedElapsedMs)
                .execTimeMs(execTimeMs)
                .memoryKb(memoryKb)
                .judgeStatus(judgeStatus)
                .testcaseResults(testcaseResults)
                .build();
    }

    public boolean isSolved() {
        return this.judgeStatus != null && this.judgeStatus.isSolved();
    }

    public void applyScore(int scoreValue) {
        this.scoreValue = scoreValue;
    }
}
