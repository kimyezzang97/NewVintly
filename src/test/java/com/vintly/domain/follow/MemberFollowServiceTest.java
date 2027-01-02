package com.vintly.domain.follow;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.follow.dto.FollowInfo;
import com.vintly.domain.follow.entity.MemberFollow;
import com.vintly.domain.follow.repo.MemberFollowRepository;
import com.vintly.domain.follow.service.MemberFollowService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemberFollowServiceTest {

    @Mock private MemberFollowRepository followRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private MemberBlockService memberBlockService;

    @InjectMocks
    private MemberFollowService followService;

    private Member member(Long id, String nickname) {
        return new Member(id, id + "@test.com", "pw", nickname, null, "ROLE_USER", Use.Y, null, null);
    }

    @Test
    @DisplayName("정상 회원을 팔로우하면 팔로우 저장 후 최신 팔로워/팔로잉 수를 반환한다.")
    void follow_savesAndReturnsCounts() {
        Member me = member(1L, "빈틀리");
        Member target = member(2L, "아메카지러버");

        given(memberRepository.findById(1L)).willReturn(Optional.of(me));
        given(memberRepository.findById(2L)).willReturn(Optional.of(target));
        given(memberBlockService.isBlockedBy(1L, 2L)).willReturn(false);
        given(memberBlockService.isBlockedBy(2L, 1L)).willReturn(false);
        given(followRepository.existsByFollowerIdAndFollowingId(1L, 2L)).willReturn(false);
        given(followRepository.countFollowers(2L)).willReturn(10L);
        given(followRepository.countFollowing(2L)).willReturn(3L);

        FollowInfo.FollowStatus status = followService.follow(1L, 2L);

        assertThat(status.following()).isTrue();
        assertThat(status.followerCount()).isEqualTo(10L);
        assertThat(status.followingCount()).isEqualTo(3L);
        verify(followRepository).save(any(MemberFollow.class));
    }

    @Test
    @DisplayName("자기 자신 팔로우 및 차단 관계인 회원 팔로우는 거부된다.")
    void follow_rejectsSelfOrBlocked() {
        assertThatThrownBy(() -> followService.follow(1L, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("자기 자신");

        Member me = member(1L, "빈틀리");
        Member target = member(2L, "차단유저");
        given(memberRepository.findById(1L)).willReturn(Optional.of(me));
        given(memberRepository.findById(2L)).willReturn(Optional.of(target));
        given(memberBlockService.isBlockedBy(1L, 2L)).willReturn(true);

        assertThatThrownBy(() -> followService.follow(1L, 2L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("차단");
    }

    @Test
    @DisplayName("닉네임 유저 검색 시 차단 회원을 제외하고 내 팔로우 여부를 함께 반환한다.")
    void searchUsers_excludesBlockedAndIncludesFollowingFlag() {
        Member u2 = member(2L, "성수빈티지");
        Member u3 = member(3L, "성수워크웨어");

        given(memberBlockService.findBlockedIds(1L)).willReturn(List.of(99L));
        given(followRepository.searchActiveMembersByNickname("성수", List.of(99L), 20))
                .willReturn(List.of(u2, u3));
        given(followRepository.findFollowingIdsIn(1L, List.of(2L, 3L))).willReturn(Set.of(2L));

        List<FollowInfo.UserSummary> results = followService.searchUsers("성수", 1L);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).following()).isTrue();
        assertThat(results.get(1).following()).isFalse();
    }
}
