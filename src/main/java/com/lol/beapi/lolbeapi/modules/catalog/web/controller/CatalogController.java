package com.lol.beapi.lolbeapi.modules.catalog.web.controller;

import com.lol.beapi.lolbeapi.common.dto.ApiResponse;
import com.lol.beapi.lolbeapi.common.util.RequestContextHolder;
import com.lol.beapi.lolbeapi.modules.catalog.service.CatalogService;
import com.lol.beapi.lolbeapi.modules.catalog.web.response.ListOfAlgorithmsResponse;
import com.lol.beapi.lolbeapi.modules.catalog.web.response.ListOfItemsResponse;
import com.lol.beapi.lolbeapi.modules.catalog.web.response.ListOfSpellsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping("/algorithms")
    public ApiResponse<ListOfAlgorithmsResponse> getAlgorithms() {
        return ApiResponse.success(catalogService.getAlgorithms(), RequestContextHolder.getRequestId());
    }

    @GetMapping("/items")
    public ApiResponse<ListOfItemsResponse> getItems() {
        return ApiResponse.success(catalogService.getItems(), RequestContextHolder.getRequestId());
    }

    @GetMapping("/spells")
    public ApiResponse<ListOfSpellsResponse> getSpells() {
        return ApiResponse.success(catalogService.getSpells(), RequestContextHolder.getRequestId());
    }
}
