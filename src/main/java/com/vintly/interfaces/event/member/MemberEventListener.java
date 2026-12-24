package com.vintly.interfaces.event.member;

import com.vintly.domain.event.MemberEvent;
import com.vintly.domain.mail.entity.Mail;
import com.vintly.domain.mail.service.MailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;

@Component
@Slf4j
public class MemberEventListener {

    private final MailService mailService;

    public MemberEventListener(MailService mailService) {
        this.mailService = mailService;
    }

    @Async // 비동기 처리
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT) // 예약 커밋 후 수행
    public void joinMailSend(MemberEvent memberEvent) {
        Mail mail = new Mail(memberEvent.getEmailAddress(), memberEvent.getEmailTitle(),
                memberEvent.getEmailMsg());

        HashMap<String, Object> emailValues = new HashMap<>();
        emailValues.put("nickname", memberEvent.getNickname());

        // '+' 등이 포함된 이메일 주소가 쿼리스트링에서 공백으로 깨지지 않도록 application/x-www-form-urlencoded 규격으로 인코딩한다.
        String verifyUrl = UriComponentsBuilder.fromUriString(memberEvent.getBaseUrl())
                .path("/api/v1/auth/verify")
                .queryParam("code", URLEncoder.encode(memberEvent.getEmailCode(), StandardCharsets.UTF_8))
                .queryParam("email", URLEncoder.encode(memberEvent.getEmailAddress(), StandardCharsets.UTF_8))
                .build(true)
                .toUriString();
        emailValues.put("url", verifyUrl);

        mailService.mailSend(mail, emailValues, "join");
    }
}
