package com.localia.api.team.service;

import com.localia.api.business.entity.Business;
import com.localia.api.business.exception.BusinessNotFoundException;
import com.localia.api.team.entity.BusinessMember;
import com.localia.api.team.entity.BusinessRole;
import com.localia.api.team.exception.BusinessAccessDeniedException;
import com.localia.api.team.repository.BusinessMemberRepository;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;

/**
 * Único lugar donde se decide qué puede hacer un usuario en un negocio.
 * Consulta la base en cada pedido, así un cambio de rol rige de inmediato.
 */
@Service
public class BusinessAccessService {

    private final BusinessMemberRepository memberRepository;

    public BusinessAccessService(BusinessMemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    /** Dueño o empleado. Quien no pertenece al negocio recibe 404. */
    public BusinessMember requireMember(User user, Long businessId) {
        return memberRepository.findByBusinessIdAndUserId(businessId, user.getId())
                .orElseThrow(() -> new BusinessNotFoundException(businessId));
    }

    /** Solo dueños. Un empleado recibe 403. */
    public Business requireOwner(User user, Long businessId) {
        BusinessMember member = requireMember(user, businessId);

        if (member.getRole() != BusinessRole.OWNER) {
            throw new BusinessAccessDeniedException();
        }

        return member.getBusiness();
    }
}
