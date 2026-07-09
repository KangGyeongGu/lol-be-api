package com.lol.beapi.lolbeapi.modules.game.web.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ShopPurchaseRequest(
        @NotNull(message = "items는 필수입니다.")
        @Size(max = 3, message = "items는 최대 3개까지 가능합니다.")
        @Valid
        List<ShopPurchaseItem> items,

        @NotNull(message = "spells는 필수입니다.")
        @Size(max = 2, message = "spells는 최대 2개까지 가능합니다.")
        @Valid
        List<ShopPurchaseSpell> spells
) {
    @AssertTrue(message = "items 또는 spells 중 하나 이상이 필요합니다.")
    public boolean isAtLeastOneSelected() {
        return !items.isEmpty() || !spells.isEmpty();
    }
}
