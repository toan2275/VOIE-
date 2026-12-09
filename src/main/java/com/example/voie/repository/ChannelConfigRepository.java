package com.example.voie.repository;

import com.example.voie.entity.ChannelConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ChannelConfigRepository extends JpaRepository<ChannelConfig, String> {
    Optional<ChannelConfig> findByPageId(String pageId);
}
