package com.example.voie.service;

import com.example.voie.entity.dto.request.UpsertChannelConfigRequest;
import com.example.voie.entity.dto.response.ChannelConfigResponse;

import java.util.List;

public interface ChannelConfigService {
    List<ChannelConfigResponse> getAllChannels();
    ChannelConfigResponse upsertChannel(UpsertChannelConfigRequest request);
    ChannelConfigResponse toggleWebhook(String id, boolean enabled);
}
