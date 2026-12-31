package com.vintly.infra.member;

import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.Use;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface MemberJpaRepository extends JpaRepository<Member, Long> {

    // email 중복 확인-
    Boolean existsByEmail(String email);

    // 닉네임 중복 확인
    Boolean existsByNickname(String nickname);

    // 인증기간 지난 ID 삭제
    Integer deleteByCreatedAtBeforeAndUseStatus(LocalDateTime today, Use use);

    // 이메일 코드, 이메일로 Member 엔티티 가져오기
    Optional<Member> findByEmailCodeAndEmail(String code, String email);

    // login 시 email(ID로 씀) 로 유저 정보 가져오기
    Optional<Member> findByEmail(String email);

    // 카카오 고유 ID로 유저 정보 가져오기
    Optional<Member> findByKakaoId(String kakaoId);

    Member save(Member member);

    long countByUseStatus(Use useStatus);
}
