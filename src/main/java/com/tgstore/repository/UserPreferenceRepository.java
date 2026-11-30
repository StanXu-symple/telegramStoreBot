package com.tgstore.repository;

import com.tgstore.model.entity.UserPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 用户偏好设置仓储。
 */
public interface UserPreferenceRepository extends JpaRepository<UserPreference, Long> {

    /** 查询全体用户的偏好记录（用于公告广播时过滤关闭通知的用户） */
    List<UserPreference> findByNotificationsEnabledTrue();
}
