package com.lol.beapi.lolbeapi.modules.catalog.repository;

import com.lol.beapi.lolbeapi.modules.catalog.domain.Item;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ItemRepository extends JpaRepository<Item, UUID> {

    List<Item> findByIsActiveTrue();
}
