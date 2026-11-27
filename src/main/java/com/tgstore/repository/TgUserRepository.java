package com.tgstore.repository;

import com.tgstore.model.entity.TgUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TgUserRepository extends JpaRepository<TgUser, Long> {

    Optional<TgUser> findByTelegramId(Long telegramId);

    List<TgUser> findAllByOrderByCreatedAtDesc();
}
