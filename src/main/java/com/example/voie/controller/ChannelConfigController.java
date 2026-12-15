package com.example.voie.controller;

import com.example.voie.entity.dto.request.UpsertChannelConfigRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.ChannelConfigResponse;
import com.example.voie.entity.dto.response.ChannelSyncResponse;
import com.example.voie.service.ChannelConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@Tag(name = "Channel Integration", description = "Facebook Page & social channel webhook configuration")
public class ChannelConfigController {

    private final ChannelConfigService channelConfigService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "List connected sales channels and webhook configurations")
    public BaseResponse<List<ChannelConfigResponse>> getAllChannels() {
        return BaseResponse.success(channelConfigService.getAllChannels(), "Lấy danh sách cấu hình kênh bán thành công");
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Register or update a sales channel configuration")
    public BaseResponse<ChannelConfigResponse> upsertChannel(@Valid @RequestBody UpsertChannelConfigRequest request) {
        return BaseResponse.success(channelConfigService.upsertChannel(request), "Đã lưu cấu hình kênh bán");
    }

    @PatchMapping("/{id}/webhook")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Toggle webhook active flag for a channel")
    public BaseResponse<ChannelConfigResponse> toggleWebhook(
            @PathVariable String id,
            @RequestParam boolean enabled) {
        return BaseResponse.success(channelConfigService.toggleWebhook(id, enabled));
    }

    @PostMapping("/{id}/verify")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Verify Fanpage ID and Page Access Token directly against Facebook Graph API")
    public BaseResponse<ChannelConfigResponse> verifyChannel(@PathVariable String id) {
        return BaseResponse.success(
                channelConfigService.verifyChannelConnection(id),
                "Đã xác thực kết nối Fanpage với Facebook Graph API"
        );
    }

    @PostMapping("/{id}/sync")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Sync recent posts and customer comments directly from Facebook Graph API")
    public BaseResponse<ChannelSyncResponse> syncChannel(@PathVariable String id) {
        ChannelSyncResponse result = channelConfigService.syncChannelFromFacebook(id);
        return BaseResponse.success(result, result.getMessage());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Remove a sales channel configuration")
    public BaseResponse<Void> deleteChannel(@PathVariable String id) {
        channelConfigService.deleteChannel(id);
        return BaseResponse.success(null, "Đã xóa cấu hình kênh bán");
    }
}
