package com.vintly.domain.vintagerequest;

import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VintageRegisterRequestTest {

    @Test
    @DisplayName("유효한 요청으로 생성 시 입력값을 trim하고 빈 인스타그램은 null, 초기 상태는 PENDING으로 설정한다.")
    void create_normalizesFieldsAndSetsPending() {
        // Arrange
        Member member = new Member(1L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);

        // Act
        VintageRegisterRequest req = VintageRegisterRequest.create(
                member,
                "  연남 빈티지  ",
                "  서울 마포구 연남동 12-3  ",
                "   ",
                "  홍길동  ",
                "  010-1234-5678  ",
                true
        );

        // Assert
        assertThat(req.getShopName()).isEqualTo("연남 빈티지");
        assertThat(req.getAddress()).isEqualTo("서울 마포구 연남동 12-3");
        assertThat(req.getInstagram()).isNull();
        assertThat(req.getOwnerName()).isEqualTo("홍길동");
        assertThat(req.getContact()).isEqualTo("010-1234-5678");
        assertThat(req.isPrivacyAgreed()).isTrue();
        assertThat(req.getPrivacyAgreedAt()).isNotNull();
        assertThat(req.getStatus()).isEqualTo(VintageRegisterRequestStatus.PENDING);
    }

    @Test
    @DisplayName("개인정보 수집·이용에 동의하지 않으면 생성 시 예외를 던진다.")
    void create_rejectsWhenPrivacyNotAgreed() {
        // Arrange
        Member member = new Member(1L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);

        // Act & Assert
        assertThatThrownBy(() -> VintageRegisterRequest.create(
                member, "연남 빈티지", "서울 마포구", "@insta", "홍길동", "010-1234-5678", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("개인정보");
    }

    @Test
    @DisplayName("PENDING 상태의 요청은 승인/반려할 수 있고 이미 처리된 요청은 재처리할 수 없다.")
    void approveAndReject_transitionGuards() {
        // Arrange
        Member member = new Member(1L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);
        VintageRegisterRequest req1 = VintageRegisterRequest.create(
                member, "샵1", "주소1", "@shop1", "김대표", "010-1111-2222", true);
        VintageRegisterRequest req2 = VintageRegisterRequest.create(
                member, "샵2", "주소2", null, "이대표", "010-3333-4444", true);

        // Act
        req1.approve("  등록 완료  ");
        req2.reject("중복 요청");

        // Assert
        assertThat(req1.getStatus()).isEqualTo(VintageRegisterRequestStatus.APPROVED);
        assertThat(req1.getAdminMemo()).isEqualTo("등록 완료");
        assertThat(req2.getStatus()).isEqualTo(VintageRegisterRequestStatus.REJECTED);
        assertThat(req2.getAdminMemo()).isEqualTo("중복 요청");

        assertThatThrownBy(() -> req1.reject("재처리"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> req2.approve("재처리"))
                .isInstanceOf(IllegalStateException.class);
    }
}
