package com.lol.beapi.lolbeapi.modules.judge.domain;

/**
 * 채점 결과
 *
 * <pre>
 * AC  — Accepted (정답)
 * WA  — Wrong Answer (오답)
 * TLE — Time Limit Exceeded (시간 초과)
 * MLE — Memory Limit Exceeded (메모리 초과)
 * CE  — Compile Error (컴파일 오류)
 * RE  — Runtime Error (런타임 오류)
 * </pre>
 */
public enum JudgeStatus {
    AC,
    WA,
    TLE,
    MLE,
    CE,
    RE;

    public boolean isSolved() {
        return this == AC;
    }
}
