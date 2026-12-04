package com.tgstore.repository;

import com.tgstore.model.entity.WebEmailCode;
import com.tgstore.model.enums.EmailCodePurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Web 商城邮箱验证码记录数据访问接口。
 */
public interface WebEmailCodeRepository extends JpaRepository<WebEmailCode, Long> {

    /** 查询指定邮箱与用途下最新生成的一条验证码记录 */
    Optional<WebEmailCode> findFirstByEmailAndPurposeOrderByCreatedAtDesc(String email, EmailCodePurpose purpose);
}
