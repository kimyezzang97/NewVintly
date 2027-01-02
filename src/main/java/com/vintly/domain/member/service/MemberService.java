package com.vintly.domain.member.service;

import com.vintly.infra.kakao.KakaoOAuthClient;
import com.vintly.interfaces.auth.AuthException;
import com.vintly.domain.member.Use;
import com.vintly.interfaces.member.MemberException;
import com.vintly.interfaces.member.MemberRequest;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.board.repo.BoardCommentRepository;
import com.vintly.domain.block.repo.MemberBlockRepository;
import com.vintly.domain.board.repo.BoardLikeRepository;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.feed.repo.FeedRepository;
import com.vintly.domain.follow.repo.MemberFollowRepository;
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
import java.util.Base64;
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
    private final MemberFollowRepository memberFollowRepository;
    private final FeedRepository feedRepository;

    @Autowired
    public MemberService(MemberRepository memberRepository, BCryptPasswordEncoder bCryptPasswordEncoder,
                         VintageCommentRepository vintageCommentRepository,
                         BoardCommentRepository boardCommentRepository,
                         BoardRepository boardRepository,
                         BoardLikeRepository boardLikeRepository,
                         VintageLikeRepository vintageLikeRepository,
                         MemberBlockRepository memberBlockRepository,
                         MemberFollowRepository memberFollowRepository,
                         FeedRepository feedRepository) {
        this.memberRepository = memberRepository;
        this.bCryptPasswordEncoder = bCryptPasswordEncoder;
        this.vintageCommentRepository = vintageCommentRepository;
        this.boardCommentRepository = boardCommentRepository;
        this.boardRepository = boardRepository;
        this.boardLikeRepository = boardLikeRepository;
        this.vintageLikeRepository = vintageLikeRepository;
        this.memberBlockRepository = memberBlockRepository;
        this.memberFollowRepository = memberFollowRepository;
        this.feedRepository = feedRepository;
    }

    public MemberService(MemberRepository memberRepository, BCryptPasswordEncoder bCryptPasswordEncoder,
                         VintageCommentRepository vintageCommentRepository,
                         BoardCommentRepository boardCommentRepository,
                         BoardRepository boardRepository,
                         BoardLikeRepository boardLikeRepository,
                         VintageLikeRepository vintageLikeRepository,
                         MemberBlockRepository memberBlockRepository) {
        this(memberRepository, bCryptPasswordEncoder, vintageCommentRepository,
                boardCommentRepository, boardRepository, boardLikeRepository,
                vintageLikeRepository, memberBlockRepository, null, null);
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

    @Transactional(readOnly = true)
    public Optional<Member> findById(Long memberId) {
        return memberRepository.findById(memberId);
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
    public String updateBio(String email, String bio) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);
        member.updateBio(bio);
        return member.getBio();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updatePassword(String email, String currentPassword, String newPassword) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);
        updatePassword(member, currentPassword, newPassword);
    }

    // 비밀번호 변경
    @Transactional(rollbackFor = Exception.class)
    public void updatePassword(Member member, String currentPassword, String newPassword) {
        if (member.isSocialOnly()) {
            throw new MemberException.SocialAccountPasswordException();
        }
        if (!bCryptPasswordEncoder.matches(currentPassword, member.getPassword())) {
            throw new MemberException.PasswordNotMatchException();
        }
        member.changePassword(bCryptPasswordEncoder.encode(newPassword));
    }

    // 회원 탈퇴 (member 행 물리 삭제, 작성 글/댓글은 익명화해 보존)
    @Transactional(rollbackFor = Exception.class)
    public void withdrawMember(Member member, String password) {
        if (!member.isSocialOnly()) {
            if (password == null || password.isBlank() || !bCryptPasswordEncoder.matches(password, member.getPassword())) {
                throw new MemberException.PasswordNotMatchException();
            }
        }
        String deletedNickname = "del_" + member.getMemberId();

        // 작성 글/댓글은 남기고 작성자 표기만 익명화
        boardRepository.anonymizeMemberInBoards(member, deletedNickname);
        vintageCommentRepository.anonymizeMemberInComments(member, deletedNickname);
        boardCommentRepository.anonymizeMemberInComments(member, deletedNickname);
        if (feedRepository != null) {
            feedRepository.anonymizeMemberInFeeds(member, deletedNickname);
            feedRepository.anonymizeMemberInComments(member, deletedNickname);
        }

        // 좋아요는 회원과 함께 사라져야 카운트가 어긋나지 않음
        boardLikeRepository.deleteAllByMember(member);
        vintageLikeRepository.deleteAllByMember(member);
        if (feedRepository != null) {
            feedRepository.deleteAllLikesByMember(member);
        }

        // 팔로우 관계 정리
        if (memberFollowRepository != null) {
            memberFollowRepository.deleteAllByMemberId(member.getMemberId());
        }

        // 차단은 개인 설정이라 남길 이유가 없다. 차단한 쪽이든 당한 쪽이든 이 회원이 걸린 행을 지운다.
        // (감사 기록인 report 는 반대로 그대로 남긴다 — CLAUDE.md 탈퇴 절차 참고)
        memberBlockRepository.deleteAllByMemberId(member.getMemberId());

        memberRepository.delete(member);
    }

    public record KakaoMemberResult(Member member, boolean newMember) {}

    // 카카오 OAuth 사용자 조회 · 기존 정상 계정 자동 연동 · 신규 원클릭 가입
    @Transactional(rollbackFor = Exception.class)
    public KakaoMemberResult findOrRegisterKakaoMember(KakaoOAuthClient.KakaoUserProfile profile) {
        String kakaoId = profile.kakaoId();

        // 1) 이미 카카오로 연동/가입된 계정 조회
        Optional<Member> byKakaoId = memberRepository.findByKakaoId(kakaoId);
        if (byKakaoId.isPresent()) {
            Member existing = byKakaoId.get();
            validateActiveForSocialLogin(existing);
            return new KakaoMemberResult(existing, false);
        }

        // 2) 카카오가 인증된 이메일을 제공한 경우, 동일 이메일 정상(Y) 계정 자동 연동
        String verifiedEmail = (profile.hasVerifiedEmail() && profile.email().length() <= 64)
                ? profile.email()
                : null;
        if (verifiedEmail != null) {
            Optional<Member> byEmail = memberRepository.findByEmail(verifiedEmail);
            if (byEmail.isPresent()) {
                Member existing = byEmail.get();
                if (existing.getUseStatus() == Use.X) {
                    throw new AuthException.KakaoOAuthException(403, "이용이 제한된 계정입니다.");
                }
                if (existing.getUseStatus() == Use.K) {
                    throw new AuthException.KakaoOAuthException(409, "이미 가입된 이메일입니다. 이메일 인증을 완료해주세요.");
                }
                existing.linkKakao(kakaoId);
                return new KakaoMemberResult(memberRepository.save(existing), false);
            }
        }

        // 3) 신규 카카오 전용 회원 원클릭 가입
        String resolvedEmail = verifiedEmail != null
                ? verifiedEmail
                : "kakao_" + kakaoId + "@vintly.social";

        Optional<Member> byResolvedEmail = memberRepository.findByEmail(resolvedEmail);
        if (byResolvedEmail.isPresent()) {
            Member existing = byResolvedEmail.get();
            validateActiveForSocialLogin(existing);
            if (existing.getKakaoId() == null) {
                existing.linkKakao(kakaoId);
                return new KakaoMemberResult(memberRepository.save(existing), false);
            }
            return new KakaoMemberResult(existing, false);
        }

        String nickname = generateUniqueSocialNickname(profile.nickname());
        String encodedRandomPassword = bCryptPasswordEncoder.encode(generateRandomPassword());
        Member created = Member.createKakaoMember(resolvedEmail, encodedRandomPassword, nickname, kakaoId);

        try {
            return new KakaoMemberResult(memberRepository.save(created), true);
        } catch (DataIntegrityViolationException e) {
            // 동시 첫 로그인 경합 시 기존 저장된 카카오 회원을 재조회해 복구한다
            return memberRepository.findByKakaoId(kakaoId)
                    .map(existing -> {
                        validateActiveForSocialLogin(existing);
                        return new KakaoMemberResult(existing, false);
                    })
                    .orElseThrow(() -> new AuthException.KakaoOAuthException(409, "계정 생성 중 충돌이 발생했습니다. 다시 시도해 주세요."));
        }
    }

    private void validateActiveForSocialLogin(Member member) {
        if (member.getUseStatus() == Use.X) {
            throw new AuthException.KakaoOAuthException(403, "이용이 제한된 계정입니다.");
        }
        if (member.getUseStatus() != Use.Y) {
            throw new AuthException.KakaoOAuthException(403, "이메일 인증이 완료되지 않은 계정입니다.");
        }
    }

    /**
     * 카카오 닉네임을 Vintly 규칙(2~10자, 한글/영문/숫자/_/-, del_ 금지)에 맞게 정제하고
     * 중복 시 숫자 접미사를 붙여 유일한 닉네임을 생성한다.
     */
    String generateUniqueSocialNickname(String rawNickname) {
        String cleaned = rawNickname == null ? "" : rawNickname.replaceAll("[^가-힣A-Za-z0-9_-]", "");
        while (cleaned.startsWith("del_")) {
            cleaned = cleaned.substring(4);
        }
        if (cleaned.length() > 10) {
            cleaned = cleaned.substring(0, 10);
        }
        String base = cleaned.length() >= 2 ? cleaned : "빈티지";

        if (!memberRepository.existsByNickname(base)) {
            return base;
        }

        String prefix = base.length() > 6 ? base.substring(0, 6) : base;
        for (int attempt = 0; attempt < 20; attempt++) {
            int suffix = 100 + SECURE_RANDOM.nextInt(9900); // 3~4자리
            String candidate = prefix + suffix;
            if (candidate.length() > 10) {
                candidate = candidate.substring(0, 10);
            }
            if (!candidate.startsWith("del_") && !memberRepository.existsByNickname(candidate)) {
                return candidate;
            }
        }

        return "v_" + (10000000 + SECURE_RANDOM.nextInt(90000000));
    }

    private String generateRandomPassword() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
