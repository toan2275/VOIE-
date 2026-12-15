package com.example.voie.service;

import com.example.voie.entity.dto.request.UpsertChannelConfigRequest;
import com.example.voie.entity.dto.response.ChannelConfigResponse;
import com.example.voie.entity.dto.response.ChannelSyncResponse;

import java.util.List;

public interface ChannelConfigService {
    List<ChannelConfigResponse> getAllChannels();
    ChannelConfigResponse upsertChannel(UpsertChannelConfigRequest request);
    ChannelConfigResponse toggleWebhook(String id, boolean enabled);
    ChannelConfigResponse verifyChannelConnection(String id);
    ChannelSyncResponse syncChannelFromFacebook(String id);
    ChannelSyncResponse syncConnectedFacebookChannels();
    void deleteChannel(String id);
}
