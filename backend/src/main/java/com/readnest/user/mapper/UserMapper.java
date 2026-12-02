// Purpose: map user entities to safe profile response DTOs.
package com.readnest.user.mapper;

import com.readnest.auth.dto.UserProfileResponse;
import com.readnest.user.entity.UserEntity;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    public UserProfileResponse toProfileResponse(UserEntity user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                user.getPreferredLanguageCode()
        );
    }
}
