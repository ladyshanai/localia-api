package com.localia.api.team.controller;

import com.localia.api.team.dto.InviteMemberRequest;
import com.localia.api.team.dto.TeamResponse;
import com.localia.api.team.dto.UpdateMemberRoleRequest;
import com.localia.api.team.service.TeamService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/businesses/{businessId}/team")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping
    public ResponseEntity<TeamResponse> getTeam(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId
    ) {
        return ResponseEntity.ok(teamService.getTeam(user, businessId));
    }

    @PostMapping("/invitations")
    public ResponseEntity<TeamResponse> invite(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @Valid @RequestBody InviteMemberRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(teamService.invite(user, businessId, request));
    }

    @DeleteMapping("/invitations/{invitationId}")
    public ResponseEntity<Void> cancelInvitation(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long invitationId
    ) {
        teamService.cancelInvitation(user, businessId, invitationId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/members/{memberId}")
    public ResponseEntity<TeamResponse> updateRole(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long memberId,
            @Valid @RequestBody UpdateMemberRoleRequest request
    ) {
        return ResponseEntity.ok(
                teamService.updateRole(user, businessId, memberId, request.role())
        );
    }

    @DeleteMapping("/members/{memberId}")
    public ResponseEntity<Void> removeMember(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long memberId
    ) {
        teamService.removeMember(user, businessId, memberId);
        return ResponseEntity.noContent().build();
    }
}
