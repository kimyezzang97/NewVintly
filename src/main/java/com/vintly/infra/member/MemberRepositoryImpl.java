package com.vintly.infra.member;

import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.repo.MemberRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class MemberRepositoryImpl implements MemberRepository {

    private final MemberJpaRepository memberJpaRepository;
    private final MemberQueryDslRepository memberQueryDslRepository;

    public MemberRepositoryImpl(
            MemberJpaRepository memberJpaRepository,
            MemberQueryDslRepository memberQueryDslRepository
    ) {
        this.memberJpaRepository = memberJpaRepository;
        this.memberQueryDslRepository = memberQueryDslRepository;
    }

    @Override
    public Boolean existsByEmail(String email) {
        return memberJpaRepository.existsByEmail(email);
    }

    @Override
    public Boolean existsByNickname(String nickname) {
        return memberJpaRepository.existsByNickname(nickname);
    }

    @Override
    public Integer deleteByCreatedAtBeforeAndUseStatus(LocalDateTime today, Use use) {
        return memberJpaRepository.deleteByCreatedAtBeforeAndUseStatus(today, use);
    }

    @Override
    public Optional<Member> findByEmailCodeAndEmail(String code, String email) {
        return memberJpaRepository.findByEmailCodeAndEmail(code, email);
    }

    @Override
    public Optional<Member> findByEmail(String email) {
        return memberJpaRepository.findByEmail(email);
    }

    @Override
    public Optional<Member> findByKakaoId(String kakaoId) {
        return memberJpaRepository.findByKakaoId(kakaoId);
    }

    @Override
    public Member save(Member member) {
        return memberJpaRepository.saveAndFlush(member);
    }

    @Override
    public void delete(Member member) {
        memberJpaRepository.delete(member);
    }

    @Override
    public void deleteAll() {
        memberJpaRepository.deleteAll();
    }

    @Override
    public Optional<Member> findById(Long memberId) {
        return memberJpaRepository.findById(memberId);
    }

    @Override
    public Member getReferenceById(Long memberId) {
        return memberJpaRepository.getReferenceById(memberId);
    }

    @Override
    public Page<Member> findAdminMembers(String keyword, Use status, Pageable pageable) {
        return memberQueryDslRepository.findAdminMembers(keyword, status, pageable);
    }

    @Override
    public long countAll() {
        return memberJpaRepository.count();
    }

    @Override
    public long countByUseStatus(Use useStatus) {
        return memberJpaRepository.countByUseStatus(useStatus);
    }
}
