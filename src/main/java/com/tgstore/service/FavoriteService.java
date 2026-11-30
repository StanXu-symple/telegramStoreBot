package com.tgstore.service;

import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.UserFavorite;
import com.tgstore.repository.ProductRepository;
import com.tgstore.repository.UserFavoriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 商品收藏服务。
 * <p>用户可在商品详情页收藏/取消收藏商品，收藏列表在主菜单“收藏”入口查看。
 * 收藏页的具体样式与交互细节在 Jk 侧未验证，本期按常规列表形态实现，待手机核对。</p>
 */
@Service
public class FavoriteService {

    private final UserFavoriteRepository userFavoriteRepository;
    private final ProductRepository productRepository;

    public FavoriteService(UserFavoriteRepository userFavoriteRepository, ProductRepository productRepository) {
        this.userFavoriteRepository = userFavoriteRepository;
        this.productRepository = productRepository;
    }

    /**
     * 切换收藏状态：未收藏则收藏，已收藏则取消收藏。
     *
     * @param tgUserId  用户主键 ID
     * @param productId 商品 ID
     * @return 切换后是否为已收藏
     */
    @Transactional
    public boolean toggleFavorite(Long tgUserId, Long productId) {
        return userFavoriteRepository.findByTgUserIdAndProductId(tgUserId, productId)
                .map(existing -> {
                    userFavoriteRepository.delete(existing);
                    return false;
                })
                .orElseGet(() -> {
                    UserFavorite favorite = new UserFavorite();
                    favorite.setTgUserId(tgUserId);
                    favorite.setProductId(productId);
                    favorite.setCreatedAt(LocalDateTime.now());
                    userFavoriteRepository.save(favorite);
                    return true;
                });
    }

    /**
     * 判断用户是否已收藏某商品。
     *
     * @param tgUserId  用户主键 ID
     * @param productId 商品 ID
     * @return 是否已收藏
     */
    public boolean isFavorite(Long tgUserId, Long productId) {
        return userFavoriteRepository.findByTgUserIdAndProductId(tgUserId, productId).isPresent();
    }

    /**
     * 列出用户收藏的商品（按收藏时间倒序，已下架商品自动跳过）。
     *
     * @param tgUserId 用户主键 ID
     * @return 收藏商品列表
     */
    public List<Product> listFavoriteProducts(Long tgUserId) {
        List<Product> products = new ArrayList<>();
        for (UserFavorite favorite : userFavoriteRepository.findByTgUserIdOrderByCreatedAtDesc(tgUserId)) {
            productRepository.findById(favorite.getProductId()).ifPresent(product -> {
                if (Boolean.TRUE.equals(product.getEnabled())) {
                    products.add(product);
                }
            });
        }
        return products;
    }
}
