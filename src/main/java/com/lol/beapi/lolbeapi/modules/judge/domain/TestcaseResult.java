package com.lol.beapi.lolbeapi.modules.judge.domain;

public record TestcaseResult(
        int testcaseNumber,
        boolean passed,
        int execTimeMs,
        int memoryKb,
        String detail
) {

}
