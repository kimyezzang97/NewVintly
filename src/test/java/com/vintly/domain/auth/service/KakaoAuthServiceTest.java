package com.vintly.domain.auth.service;

import com.vintly.domain.block.repo.MemberBlockRepository;
import com.vintly.domain.board.repo.BoardCommentRepository;
import com.vintly.domain.board.repo.BoardLikeRepository;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.member.AuthProvider;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.member.service.MemberService;
import com.vintly.domain.vintagecomment.repo.VintageCommentRepository;
import com.vintly.domain.vintagelike.repo.VintageLikeRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.kakao.KakaoOAuthClient;
import com.vintly.interfaces.auth.AuthException;
import com.vintly.interfaces.auth.AuthResponse;
import com.vintly.interfaces.member.MemberException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class KakaoAuthServiceTest {

    @Mock private KakaoOAuthClient kakaoOAuthClient;
    @Mock private MemberRepository memberRepository;
    @Mock private VintageCommentRepository vintageCommentRepository;
    @Mock private BoardCommentRepository boardCommentRepository;
    @Mock private BoardRepository boardRepository;
    @Mock private BoardLikeRepository boardLikeRepository;
    @Mock private VintageLikeRepository vintageLikeRepository;
    @Mock private MemberBlockRepository memberBlockRepository;
    @Mock private JWTUtil jwtUtil;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    private MemberService memberService;
    private KakaoAuthService kakaoAuthService;

    @BeforeEach
    void setUp() {
        memberService = new MemberService(
                memberRepository,
                new BCryptPasswordEncoder(),
                vintageCommentRepository,
                boardCommentRepository,
                boardRepository,
                boardLikeRepository,
                vintageLikeRepository,
                memberBlockRepository
        );
        kakaoAuthService = new KakaoAuthService(
                kakaoOAuthClient,
                memberService,
                jwtUtil,
                redisTemplate,
                "test-kakao-rest-key",
                "",
                "https://vintly.co.kr,http://localhost:3000"
        );
    }

    @Test
    @DisplayName("카카오 설정 조회 시 restApiKey가 있으면 enabled=true와 clientId를 반환한다.")
    void getConfig_returnsEnabledWhenKeyPresent() {
        AuthResponse.KakaoConfig config = kakaoAuthService.getConfig();
        assertThat(config.enabled()).isTrue();
        assertThat(config.clientId()).isEqualTo("test-kakao-rest-key");
    }

    @Test
    @DisplayName("허용되지 않은 Redirect URI로 카카오 로그인 요청 시 400 예외가 발생한다.")
    void loginWithKakao_rejectsDisallowedRedirectUri() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> kakaoAuthService.loginWithKakao("auth-code", "https://evil.example/callback", response))
                .isInstanceOf(AuthException.KakaoOAuthException.class)
                .satisfies(ex -> assertThat(((AuthException.KakaoOAuthException) ex).getStatusCode()).isEqualTo(400));
    }

    @Test
    @DisplayName("이메일 미제공 신규 카카오 사용자는 합성 이메일과 정제된 닉네임으로 가입되고 JWT·쿠키가 발급된다.")
    void loginWithKakao_registersNewUserWithoutEmail() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        given(kakaoOAuthClient.exchangeAuthorizationCode("code123", "http://localhost:3000/auth/kakao/callback"))
                .willReturn("kakao-access-token");
        given(kakaoOAuthClient.fetchUserProfile("kakao-access-token"))
                .willReturn(new KakaoOAuthClient.KakaoUserProfile("987654321", "del_홍길동!@#", null, false, false));
        given(memberRepository.findByKakaoId("987654321")).willReturn(Optional.empty());
        given(memberRepository.findByEmail("kakao_987654321@vintly.social")).willReturn(Optional.empty());
        given(memberRepository.existsByNickname("홍길동")).willReturn(false);
        given(memberRepository.save(any(Member.class))).willAnswer(invocation -> {
            Member m = invocation.getArgument(0);
            return new Member(
                    42L, m.getEmail(), m.getPassword(), m.getNickname(), null,
                    m.getRole(), m.getUseStatus(), null, null, m.getAuthProvider(), m.getKakaoId()
            );
        });
        given(jwtUtil.createJwt(eq("access"), eq("kakao_987654321@vintly.social"), eq("ROLE_USER"), eq(42L), anyLong()))
                .willReturn("vintly-access-jwt");
        given(jwtUtil.createJwt(eq("refresh"), eq("kakao_987654321@vintly.social"), eq("ROLE_USER"), eq(42L), anyLong()))
                .willReturn("vintly-refresh-jwt");
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        AuthResponse.KakaoLoginResult result = kakaoAuthService.loginWithKakao(
                "code123", "http://localhost:3000/auth/kakao/callback", response
        );

        assertThat(result.memberId()).isEqualTo(42L);
        assertThat(result.nickname()).isEqualTo("홍길동");
        assertThat(result.email()).isEqualTo("kakao_987654321@vintly.social");
        assertThat(result.authProvider()).isEqualTo("KAKAO");
        assertThat(result.newMember()).isTrue();
        assertThat(response.getHeader("access")).isEqualTo("vintly-access-jwt");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("refresh=vintly-refresh-jwt");
        verify(valueOperations).set(eq("refresh:kakao_987654321@vintly.social"), eq("vintly-refresh-jwt"), anyLong(), eq(TimeUnit.MILLISECONDS));
    }

    @Test
    @DisplayName("인증된 카카오 이메일과 동일한 정상(Y) 기존 회원이 있으면 카카오 ID를 자동 연동하고 로그인한다.")
    void loginWithKakao_autoLinksExistingActiveMemberByVerifiedEmail() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        Member localMember = new Member(10L, "user@naver.com", "encoded-pw", "기존유저", null, "ROLE_USER", Use.Y, null, null);

        given(kakaoOAuthClient.exchangeAuthorizationCode("code456", "https://vintly.co.kr/auth/kakao/callback"))
                .willReturn("kakao-access");
        given(kakaoOAuthClient.fetchUserProfile("kakao-access"))
                .willReturn(new KakaoOAuthClient.KakaoUserProfile("55555", "카카오닉", "user@naver.com", true, true));
        given(memberRepository.findByKakaoId("55555")).willReturn(Optional.empty());
        given(memberRepository.findByEmail("user@naver.com")).willReturn(Optional.of(localMember));
        given(memberRepository.save(localMember)).willReturn(localMember);
        given(jwtUtil.createJwt(eq("access"), eq("user@naver.com"), eq("ROLE_USER"), eq(10L), anyLong()))
                .willReturn("access-jwt");
        given(jwtUtil.createJwt(eq("refresh"), eq("user@naver.com"), eq("ROLE_USER"), eq(10L), anyLong()))
                .willReturn("refresh-jwt");
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        AuthResponse.KakaoLoginResult result = kakaoAuthService.loginWithKakao(
                "code456", "https://vintly.co.kr/auth/kakao/callback", response
        );

        assertThat(localMember.getKakaoId()).isEqualTo("55555");
        assertThat(localMember.getAuthProvider()).isEqualTo(AuthProvider.LOCAL);
        assertThat(result.memberId()).isEqualTo(10L);
        assertThat(result.newMember()).isFalse();
        assertThat(result.authProvider()).isEqualTo("LOCAL");
    }

    @Test
    @DisplayName("추방(X) 상태인 카카오 연동 계정은 로그인할 수 없다.")
    void loginWithKakao_blocksBannedMember() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        Member banned = new Member(11L, "kakao_1@vintly.social", "pw", "추방유저", null, "ROLE_USER", Use.X, null, null, AuthProvider.KAKAO, "1");

        given(kakaoOAuthClient.exchangeAuthorizationCode(anyString(), anyString())).willReturn("kakao-access");
        given(kakaoOAuthClient.fetchUserProfile("kakao-access"))
                .willReturn(new KakaoOAuthClient.KakaoUserProfile("1", "추방유저", null, false, false));
        given(memberRepository.findByKakaoId("1")).willReturn(Optional.of(banned));

        assertThatThrownBy(() -> kakaoAuthService.loginWithKakao("code", "http://localhost:3000/auth/kakao/callback", response))
                .isInstanceOf(AuthException.KakaoOAuthException.class)
                .satisfies(ex -> assertThat(((AuthException.KakaoOAuthException) ex).getStatusCode()).isEqualTo(403));
    }

    @Test
    @DisplayName("소셜 전용 계정은 비밀번호 변경이 차단되고, 비밀번호 없이 탈퇴할 수 있다.")
    void socialOnlyMember_blocksPasswordChangeAndAllowsPasswordlessWithdraw() {
        Member kakaoMember = new Member(
                20L, "kakao_20@vintly.social", "random-hash", "소셜유저", null,
                "ROLE_USER", Use.Y, null, null, AuthProvider.KAKAO, "20"
        );

        assertThatThrownBy(() -> memberService.updatePassword(kakaoMember, "any", "NewPw123!"))
                .isInstanceOf(MemberException.SocialAccountPasswordException.class);

        memberService.withdrawMember(kakaoMember, null);
        verify(memberRepository).delete(kakaoMember);
    }
}
