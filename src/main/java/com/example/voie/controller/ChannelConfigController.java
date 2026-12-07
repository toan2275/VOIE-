package com.example.voie.controller;

import com.example.voie.entity.dto.request.UpsertChannelConfigRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.ChannelConfigResponse;
import com.example.voie.service.ChannelConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/channels")
@RequiredArgsConstructor
@Tag(name = "Channel Integration (Skeleton)", description = "Facebook Page & social channel webhook configuration")
public class ChannelConfigController {

    private final ChannelConfigService channelConfigService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "[Skeleton] List connected sales channels and webhook configurations")
    public BaseResponse<List<ChannelConfigResponse>> getAllChannels() {
        return BaseResponse.success(channelConfigService.getAllChannels(), "Khung module Channel Integration đã sẵn sàng");
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "[Skeleton] Register or update a sales channel configuration")
    public BaseResponse<ChannelConfigResponse> upsertChannel(@Valid @RequestBody UpsertChannelConfigRequest request) {
        return BaseResponse.success(channelConfigService.upsertChannel(request), "Đã tiếp nhận cấu hình kênh bán (skeleton)");
    }

    @PatchMapping("/{id}/webhook")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "[Skeleton] Toggle webhook active flag for a channel")
    public BaseResponse<ChannelConfigResponse> toggleWebhook(
            @PathVariable String id,
            @RequestParam boolean enabled) {
        return BaseResponse.success(channelConfigService.toggleWebhook(id, enabled));
    }
}
