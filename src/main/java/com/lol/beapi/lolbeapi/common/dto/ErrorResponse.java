package com.lol.beapi.lolbeapi.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ErrorResponse(
        @JsonProperty("error")
        ErrorDetail errorDetail,

        @JsonProperty("meta")
        Meta meta
) {
    public static ErrorResponse of(ErrorDetail error, String requestId) {
        return new ErrorResponse(error, Meta.create(requestId));
    }

    public static ErrorResponse of(ErrorDetail error, Meta meta) {
        return new ErrorResponse(error, meta);
    }
}
