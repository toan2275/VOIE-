package com.example.voie.repository;

import com.example.voie.entity.ChannelConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChannelConfigRepository extends JpaRepository<ChannelConfig, String> {

    Optional<ChannelConfig> findByPageId(String pageId);

    List<ChannelConfig> findByWebhookEnabledTrue();

    List<ChannelConfig> findAllByOrderByUpdatedAtDesc();
}
