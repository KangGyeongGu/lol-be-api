package com.lol.beapi.lolbeapi.modules.catalog.repository;

import com.lol.beapi.lolbeapi.modules.catalog.domain.Spell;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SpellRepository extends JpaRepository<Spell, UUID> {

    List<Spell> findByIsActiveTrue();
}
