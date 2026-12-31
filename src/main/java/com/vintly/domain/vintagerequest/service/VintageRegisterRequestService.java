package com.vintly.domain.vintagerequest.service;

import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import com.vintly.domain.vintagerequest.repo.VintageRegisterRequestRepository;
import com.vintly.interfaces.member.MemberException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VintageRegisterRequestService {

    private final VintageRegisterRequestRepository requestRepository;
    private final MemberRepository memberRepository;

    @Transactional(rollbackFor = Exception.class)
    public Long create(
            Long requesterId,
            String shopName,
            String address,
            String instagram,
            String ownerName,
            String contact,
            boolean privacyAgreed
    ) {
        Member requester = memberRepository.findById(requesterId)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        VintageRegisterRequest entity = VintageRegisterRequest.create(
                requester,
                shopName,
                address,
                instagram,
                ownerName,
                contact,
                privacyAgreed
        );

        return requestRepository.save(entity).getRequestId();
    }
}
