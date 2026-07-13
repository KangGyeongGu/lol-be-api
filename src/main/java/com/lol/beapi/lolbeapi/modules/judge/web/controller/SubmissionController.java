package com.lol.beapi.lolbeapi.modules.judge.web.controller;

import com.lol.beapi.lolbeapi.common.dto.ApiResponse;
import com.lol.beapi.lolbeapi.common.util.RequestContextHolder;
import com.lol.beapi.lolbeapi.common.util.SecurityUtil;
import com.lol.beapi.lolbeapi.modules.judge.client.JudgeResultMessage;
import com.lol.beapi.lolbeapi.modules.judge.service.SubmissionService;
import com.lol.beapi.lolbeapi.modules.judge.web.request.SubmitRequest;
import com.lol.beapi.lolbeapi.modules.judge.web.response.SubmitAcceptedResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SubmissionController {

    private static final String JUDGE_SECRET_HEADER = "X-Judge-Secret";

    private final SubmissionService submissionService;

    @PostMapping("/games/{gameId}/submit")
    public ApiResponse<SubmitAcceptedResponse> submit(@PathVariable UUID gameId,
                                                      @Valid @RequestBody SubmitRequest request) {
        UUID userId = UUID.fromString(SecurityUtil.getCurrentUserId());
        SubmitAcceptedResponse accepted =
                submissionService.submit(gameId, userId, request.language(), request.sourceCode());
        return ApiResponse.success(accepted, RequestContextHolder.getRequestId());
    }

    @PostMapping("/judge/result")
    public ApiResponse<Void> judgeResult(
            @RequestHeader(value = JUDGE_SECRET_HEADER, required = false) String secret,
            @RequestBody JudgeResultMessage message) {
        submissionService.handleJudgeResult(secret, message);
        return ApiResponse.success(null, RequestContextHolder.getRequestId());
    }
}
