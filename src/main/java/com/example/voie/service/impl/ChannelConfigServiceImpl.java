package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.UpsertChannelConfigRequest;
import com.example.voie.entity.dto.response.ChannelConfigResponse;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.service.ChannelConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChannelConfigServiceImpl implements ChannelConfigService {

    private final ChannelConfigRepository channelConfigRepository;

    @Override
    public List<ChannelConfigResponse> getAllChannels() {
        // TODO: Triển khai mapping đầy đủ ChannelConfig -> ChannelConfigResponse
        return List.of();
    }

    @Override
    public ChannelConfigResponse upsertChannel(UpsertChannelConfigRequest request) {
        // TODO: Triển khai lưu và kiểm tra kết nối Graph API / Webhook
        return ChannelConfigResponse.builder()
                .platform(request.getPlatform())
                .pageId(request.getPageId())
                .pageName(request.getPageName())
                .webhookEnabled(Boolean.TRUE.equals(request.getWebhookEnabled()))
                .status("SKELETON_PENDING")
                .build();
    }

    @Override
    public ChannelConfigResponse toggleWebhook(String id, boolean enabled) {
        // TODO: Cập nhật trạng thái webhook theo ID kênh
        return ChannelConfigResponse.builder()
                .id(id)
                .webhookEnabled(enabled)
                .status("SKELETON_PENDING")
                .build();
    }
}
