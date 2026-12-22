package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopSettingRepository extends JpaRepository<ShopSetting, String> {
}
