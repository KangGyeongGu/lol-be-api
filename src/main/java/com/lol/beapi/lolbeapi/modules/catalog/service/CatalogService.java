package com.lol.beapi.lolbeapi.modules.catalog.service;

import com.lol.beapi.lolbeapi.modules.catalog.repository.AlgorithmRepository;
import com.lol.beapi.lolbeapi.modules.catalog.repository.ItemRepository;
import com.lol.beapi.lolbeapi.modules.catalog.repository.SpellRepository;
import com.lol.beapi.lolbeapi.modules.catalog.web.response.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CatalogService {

    private final ItemRepository itemRepository;
    private final SpellRepository spellRepository;
    private final AlgorithmRepository algorithmRepository;

    public ListOfAlgorithmsResponse getAlgorithms() {
        List<AlgorithmSummaryResponse> algorithms = algorithmRepository.findByIsActiveTrue()
                .stream()
                .map(AlgorithmSummaryResponse::from)
                .toList();

        return new ListOfAlgorithmsResponse(algorithms);
    }

    public ListOfItemsResponse getItems() {
        List<ItemSummaryResponse> items = itemRepository.findByIsActiveTrue()
                .stream()
                .map(ItemSummaryResponse::from)
                .toList();

        return new ListOfItemsResponse(items);
    }

    public ListOfSpellsResponse getSpells() {
        List<SpellSummaryResponse> spells = spellRepository.findByIsActiveTrue()
                .stream()
                .map(SpellSummaryResponse::from)
                .toList();

        return new ListOfSpellsResponse(spells);
    }
}
