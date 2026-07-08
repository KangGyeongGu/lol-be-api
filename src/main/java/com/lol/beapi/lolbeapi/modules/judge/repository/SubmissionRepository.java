package com.lol.beapi.lolbeapi.modules.judge.repository;

import com.lol.beapi.lolbeapi.modules.judge.domain.JudgeStatus;
import com.lol.beapi.lolbeapi.modules.judge.domain.Submission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SubmissionRepository extends JpaRepository<Submission, UUID> {

    /**
     * 한 게임의 특정 verdict 제출 목록. 정산 시 제출 집계에 사용.
     * */
    List<Submission> findByGameIdAndJudgeStatus(UUID gameId, JudgeStatus judgeStatus);
}
