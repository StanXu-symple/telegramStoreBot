package com.tgstore.repository;

import com.tgstore.model.entity.SystemSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SystemSettingRepository extends JpaRepository<SystemSetting, String> {

    List<SystemSetting> findByCategoryOrderBySettingKeyAsc(String category);
}
