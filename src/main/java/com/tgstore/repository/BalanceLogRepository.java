package com.tgstore.repository;

import com.tgstore.model.entity.BalanceLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BalanceLogRepository extends JpaRepository<BalanceLog, Long> {

    List<BalanceLog> findByTgUserIdOrderByCreatedAtDesc(Long tgUserId, Pageable pageable);

    List<BalanceLog> findTop50ByOrderByCreatedAtDesc();
}
