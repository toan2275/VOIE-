package com.example.voie.mapper;

import com.example.voie.entity.Account;
import com.example.voie.entity.UserProfile;
import com.example.voie.entity.dto.request.RegisterRequest;
import org.springframework.stereotype.Component;

@Component
public class UserProfileMapper {

    public UserProfile toUserProfile(RegisterRequest request, Account account) {
        String fullName = request.getFullName() != null ? request.getFullName().trim() : "";
        String firstName = null;
        String lastName = null;
        if (!fullName.isEmpty()) {
            int lastSpace = fullName.lastIndexOf(' ');
            if (lastSpace > 0) {
                lastName = fullName.substring(0, lastSpace).trim();
                firstName = fullName.substring(lastSpace + 1).trim();
            } else {
                firstName = fullName;
            }
        }
        String email = (request.getEmail() != null && !request.getEmail().isBlank())
                ? request.getEmail().trim().toLowerCase()
                : account.getUsername() + "@voie.local";

        return UserProfile.builder()
                .accountId(account.getId())
                .firstName(firstName)
                .lastName(lastName)
                .email(email)
                .phoneNumber(request.getPhoneNumber() != null ? request.getPhoneNumber().trim() : null)
                .build();
    }
}
