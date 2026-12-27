package com.localia.api.team.dto;

import com.localia.api.team.entity.BusinessRole;

import java.util.List;

public record TeamResponse(
        List<Member> members,
        List<Invitation> invitations
) {

    public record Member(
            Long id,
            Long userId,
            String name,
            String email,
            String pictureUrl,
            BusinessRole role,
            boolean primaryOwner
    ) {
    }

    public record Invitation(
            Long id,
            String email,
            BusinessRole role
    ) {
    }
}
