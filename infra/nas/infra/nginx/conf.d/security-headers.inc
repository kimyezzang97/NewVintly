# 공통 보안 응답 헤더
# 참고: Nginx는 하위 location에 add_header가 있으면 상위 server의 add_header를 상속하지 않으므로
# 별도 add_header를 쓰는 location(/images/ 등)에서도 이 파일을 함께 include한다.
add_header Strict-Transport-Security "max-age=31536000" always;
add_header X-Content-Type-Options "nosniff" always;
add_header X-Frame-Options "SAMEORIGIN" always;
add_header Referrer-Policy "strict-origin-when-cross-origin" always;
add_header Permissions-Policy "camera=(), microphone=(), geolocation=(self)" always;
