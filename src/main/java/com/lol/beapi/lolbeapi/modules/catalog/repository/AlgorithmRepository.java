package com.lol.beapi.lolbeapi.modules.catalog.repository;

import com.lol.beapi.lolbeapi.modules.catalog.domain.Algorithm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AlgorithmRepository extends JpaRepository<Algorithm, UUID> {

    List<Algorithm> findByIsActiveTrue();
}
