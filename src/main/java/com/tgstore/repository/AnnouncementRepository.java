package com.tgstore.repository;

import com.tgstore.model.entity.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 商城公告仓储。
 */
public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    /** 列出全部启用中的公告（最新在前，供机器人“最新动态”展示） */
    List<Announcement> findByEnabledTrueOrderByCreatedAtDesc();

    /** 列出全部公告（最新在前，供管理后台管理） */
    List<Announcement> findAllByOrderByCreatedAtDesc();
}
