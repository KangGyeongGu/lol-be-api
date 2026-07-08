package com.lol.beapi.lolbeapi.modules.user.repository;

import com.lol.beapi.lolbeapi.modules.user.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByKakaoId(String kakaoId);

    boolean existsByNickname(String nickname);
}
