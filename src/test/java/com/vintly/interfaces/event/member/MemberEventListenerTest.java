package com.vintly.interfaces.event.member;

import com.vintly.domain.event.MemberEvent;
import com.vintly.domain.mail.entity.Mail;
import com.vintly.domain.mail.service.MailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemberEventListenerTest {

    @Mock
    private MailService mailService;

    @InjectMocks
    private MemberEventListener listener;

    @Test
    @DisplayName("'+'가 포함된 이메일 주소도 인증 링크 쿼리스트링에서 '%2B'로 안전하게 URL 인코딩된다.")
    void joinMailSend_encodesPlusSignInEmailAddress() {
        // Arrange
        MemberEvent event = new MemberEvent(
                "user+tag@gmail.com",
                "tester",
                "회원가입",
                "인증해주세요",
                "123456",
                "https://vintly.co.kr"
        );

        // Act
        listener.joinMailSend(event);

        // Assert
        @SuppressWarnings("unchecked")
        ArgumentCaptor<HashMap<String, Object>> captor = ArgumentCaptor.forClass(HashMap.class);
        verify(mailService).mailSend(any(Mail.class), captor.capture(), eq("join"));
        assertThat(captor.getValue().get("url"))
                .isEqualTo("https://vintly.co.kr/api/v1/auth/verify?code=123456&email=user%2Btag%40gmail.com");
    }
}
