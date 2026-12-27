package com.localia.api.team.service;

import com.localia.api.business.entity.Business;
import com.localia.api.team.dto.InviteMemberRequest;
import com.localia.api.team.dto.TeamResponse;
import com.localia.api.team.entity.BusinessInvitation;
import com.localia.api.team.entity.BusinessMember;
import com.localia.api.team.entity.BusinessRole;
import com.localia.api.team.exception.TeamConflictException;
import com.localia.api.team.exception.TeamEntryNotFoundException;
import com.localia.api.team.repository.BusinessInvitationRepository;
import com.localia.api.team.repository.BusinessMemberRepository;
import com.localia.api.user.entity.User;
import com.localia.api.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class TeamService {

    private final BusinessAccessService accessService;
    private final BusinessMemberRepository memberRepository;
    private final BusinessInvitationRepository invitationRepository;
    private final UserRepository userRepository;

    public TeamService(
            BusinessAccessService accessService,
            BusinessMemberRepository memberRepository,
            BusinessInvitationRepository invitationRepository,
            UserRepository userRepository
    ) {
        this.accessService = accessService;
        this.memberRepository = memberRepository;
        this.invitationRepository = invitationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public TeamResponse getTeam(User user, Long businessId) {
        return toResponse(accessService.requireOwner(user, businessId));
    }

    /**
     * Si la persona ya tiene cuenta, entra al equipo en el momento.
     * Si no, queda una invitación que se activa en su primer ingreso.
     */
    @Transactional
    public TeamResponse invite(User user, Long businessId, InviteMemberRequest request) {
        Business business = accessService.requireOwner(user, businessId);
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        Optional<User> existingUser = userRepository.findByEmailIgnoreCase(email);

        if (existingUser.isPresent()) {
            if (memberRepository.existsByBusinessIdAndUserId(businessId, existingUser.get().getId())) {
                throw new TeamConflictException("Esa persona ya forma parte del equipo.");
            }
            memberRepository.save(new BusinessMember(business, existingUser.get(), request.role()));
        } else {
            if (invitationRepository.existsByBusinessIdAndEmail(businessId, email)) {
                throw new TeamConflictException("Ya hay una invitación pendiente para ese email.");
            }
            invitationRepository.save(new BusinessInvitation(business, email, request.role()));
        }

        return toResponse(business);
    }

    @Transactional
    public TeamResponse updateRole(User user, Long businessId, Long memberId, BusinessRole role) {
        Business business = accessService.requireOwner(user, businessId);
        BusinessMember member = findEditableMemberOrThrow(business, memberId);

        member.setRole(role);
        return toResponse(business);
    }

    @Transactional
    public void removeMember(User user, Long businessId, Long memberId) {
        Business business = accessService.requireOwner(user, businessId);
        memberRepository.delete(findEditableMemberOrThrow(business, memberId));
    }

    @Transactional
    public void cancelInvitation(User user, Long businessId, Long invitationId) {
        accessService.requireOwner(user, businessId);

        BusinessInvitation invitation = invitationRepository.findByIdAndBusinessId(invitationId, businessId)
                .orElseThrow(() -> new TeamEntryNotFoundException("La invitación ya no existe."));

        invitationRepository.delete(invitation);
    }

    /** Se llama al iniciar sesión, cuando Google ya verificó el email. */
    @Transactional
    public void acceptPendingInvitations(User user) {
        List<BusinessInvitation> invitations =
                invitationRepository.findAllByEmail(user.getEmail().toLowerCase(Locale.ROOT));

        for (BusinessInvitation invitation : invitations) {
            Business business = invitation.getBusiness();

            if (!memberRepository.existsByBusinessIdAndUserId(business.getId(), user.getId())) {
                memberRepository.save(new BusinessMember(business, user, invitation.getRole()));
            }
        }

        invitationRepository.deleteAll(invitations);
    }

    /** El dueño principal no se puede tocar: así un negocio nunca queda sin dueño. */
    private BusinessMember findEditableMemberOrThrow(Business business, Long memberId) {
        BusinessMember member = memberRepository.findByIdAndBusinessId(memberId, business.getId())
                .orElseThrow(() -> new TeamEntryNotFoundException("Esa persona ya no está en el equipo."));

        if (isPrimaryOwner(business, member)) {
            throw new TeamConflictException("No se puede modificar al dueño principal del negocio.");
        }

        return member;
    }

    private boolean isPrimaryOwner(Business business, BusinessMember member) {
        return business.getOwner().getId().equals(member.getUser().getId());
    }

    private TeamResponse toResponse(Business business) {
        List<TeamResponse.Member> members = memberRepository
                .findAllByBusinessIdOrderByIdAsc(business.getId())
                .stream()
                .map(member -> new TeamResponse.Member(
                        member.getId(),
                        member.getUser().getId(),
                        member.getUser().getName(),
                        member.getUser().getEmail(),
                        member.getUser().getPictureUrl(),
                        member.getRole(),
                        isPrimaryOwner(business, member)
                ))
                .toList();

        List<TeamResponse.Invitation> invitations = invitationRepository
                .findAllByBusinessIdOrderByIdAsc(business.getId())
                .stream()
                .map(invitation -> new TeamResponse.Invitation(
                        invitation.getId(),
                        invitation.getEmail(),
                        invitation.getRole()
                ))
                .toList();

        return new TeamResponse(members, invitations);
    }
}
