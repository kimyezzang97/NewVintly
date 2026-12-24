package com.vintly.domain.member.service;

import com.vintly.domain.member.Use;
import com.vintly.interfaces.member.MemberException;
import com.vintly.interfaces.member.MemberRequest;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.board.repo.BoardCommentRepository;
import com.vintly.domain.block.repo.MemberBlockRepository;
import com.vintly.domain.board.repo.BoardLikeRepository;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.vintagecomment.repo.VintageCommentRepository;
import com.vintly.domain.vintagelike.repo.VintageLikeRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
@Slf4j
public class MemberService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final VintageCommentRepository vintageCommentRepository;
    private final BoardCommentRepository boardCommentRepository;
    private final BoardRepository boardRepository;
    private final BoardLikeRepository boardLikeRepository;
    private final VintageLikeRepository vintageLikeRepository;
    private final MemberBlockRepository memberBlockRepository;

    @Autowired
    public MemberService(MemberRepository memberRepository, BCryptPasswordEncoder bCryptPasswordEncoder,
                         VintageCommentRepository vintageCommentRepository,
                         BoardCommentRepository boardCommentRepository,
                         BoardRepository boardRepository,
                         BoardLikeRepository boardLikeRepository,
                         VintageLikeRepository vintageLikeRepository,
                         MemberBlockRepository memberBlockRepository) {
        this.memberRepository = memberRepository;
        this.bCryptPasswordEncoder = bCryptPasswordEncoder;
        this.vintageCommentRepository = vintageCommentRepository;
        this.boardCommentRepository = boardCommentRepository;
        this.boardRepository = boardRepository;
        this.boardLikeRepository = boardLikeRepository;
        this.vintageLikeRepository = vintageLikeRepository;
        this.memberBlockRepository = memberBlockRepository;
    }

    // email 중복 체크
    @Transactional(readOnly = true)
    public Boolean getChkEmail(String email){
        return memberRepository.existsByEmail(email);
    }

    // nickname 중복 체크
    @Transactional(readOnly = true)
    public Boolean getChkNickname(String nickname){
        return memberRepository.existsByNickname(nickname);
    }

    // 회원가입 return : emailCode
    public String createMember(MemberRequest.JoinMember join) {
        // 이메일 중복 체크 (상태에 따라 분기)
        memberRepository.findByEmail(join.email()).ifPresent(existing -> {
            if (existing.getUseStatus() == Use.K) throw new MemberException.PendingEmailVerificationException();
            throw new MemberException.ConflictMemberException();
        });

        // 닉네임 중복 체크
        if(getChkNickname(join.nickname())) throw new MemberException.ConflictMemberException();

        // 비밀번호 암호화
        String encodePassword = bCryptPasswordEncoder.encode(join.password());

        // email code random 6자리 (암호학적 난수 생성기 사용)
        String emailCode = String.valueOf(100000 + SECURE_RANDOM.nextInt(900000));

        // 회원의 권한
        String role = "ROLE_USER";

        // 회원정보 저장 (동시 가입으로 유니크 제약 위반 시 409 변환)
        try {
            memberRepository.save(new Member(
                    null, join.email(), encodePassword, join.nickname(), emailCode, role, Use.K, null, null)
            );
        } catch (DataIntegrityViolationException e) {
            throw new MemberException.ConflictMemberException();
        }

        return emailCode;
    }

    public Optional<Member> findByEmail(String email) {
        return memberRepository.findByEmail(email);
    }

    // 닉네임 변경 (이메일로 트랜잭션 내부에서 영속 엔티티 조회)
    @Transactional(rollbackFor = Exception.class)
    public void updateNickname(String email, String nickname) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);
        updateNickname(member, nickname);
    }

    // 닉네임 변경
    @Transactional(rollbackFor = Exception.class)
    public void updateNickname(Member member, String nickname) {
        if (memberRepository.existsByNickname(nickname)) throw new MemberException.ConflictNicknameException();

        if (member.getNicknameUpdatedAt() != null) {
            LocalDate allowedAt = member.getNicknameUpdatedAt().toLocalDate().plusDays(14);
            LocalDate today = LocalDate.now();
            if (today.isBefore(allowedAt)) {
                long remainingDays = Math.max(1, ChronoUnit.DAYS.between(today, allowedAt));
                throw new MemberException.NicknameChangeTooSoonException(remainingDays);
            }
        }

        member.changeNickname(nickname);
        try {
            memberRepository.save(member);
        } catch (DataIntegrityViolationException e) {
            throw new MemberException.ConflictNicknameException();
        }
    }

    // 비밀번호 변경 (이메일로 트랜잭션 내부에서 영속 엔티티 조회)
    @Transactional(rollbackFor = Exception.class)
    public void updatePassword(String email, String currentPassword, String newPassword) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);
        updatePassword(member, currentPassword, newPassword);
    }

    // 비밀번호 변경
    @Transactional(rollbackFor = Exception.class)
    public void updatePassword(Member member, String currentPassword, String newPassword) {
        if (!bCryptPasswordEncoder.matches(currentPassword, member.getPassword())) {
            throw new MemberException.PasswordNotMatchException();
        }
        member.changePassword(bCryptPasswordEncoder.encode(newPassword));
    }

    // 회원 탈퇴 (member 행 물리 삭제, 작성 글/댓글은 익명화해 보존)
    @Transactional(rollbackFor = Exception.class)
    public void withdrawMember(Member member, String password) {
        if (!bCryptPasswordEncoder.matches(password, member.getPassword())) {
            throw new MemberException.PasswordNotMatchException();
        }
        String deletedNickname = "del_" + member.getMemberId();

        // 작성 글/댓글은 남기고 작성자 표기만 익명화
        boardRepository.anonymizeMemberInBoards(member, deletedNickname);
        vintageCommentRepository.anonymizeMemberInComments(member, deletedNickname);
        boardCommentRepository.anonymizeMemberInComments(member, deletedNickname);

        // 좋아요는 회원과 함께 사라져야 카운트가 어긋나지 않음
        boardLikeRepository.deleteAllByMember(member);
        vintageLikeRepository.deleteAllByMember(member);

        // 차단은 개인 설정이라 남길 이유가 없다. 차단한 쪽이든 당한 쪽이든 이 회원이 걸린 행을 지운다.
        // (감사 기록인 report 는 반대로 그대로 남긴다 — CLAUDE.md 탈퇴 절차 참고)
        memberBlockRepository.deleteAllByMemberId(member.getMemberId());

        memberRepository.delete(member);
    }
}
