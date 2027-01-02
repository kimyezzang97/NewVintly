# 자동화 취약점 스캐너 / 봇 프로브 즉시 연결 드롭 (444)

# 숨김 파일 접근 차단 (/.well-known 만 예외 허용)
location ~ /\.(?!well-known) {
    access_log off;
    return 444;
}

# WordPress / phpMyAdmin / 백업 파일 등 대표 스캔 경로 차단
location ~* ^/(wp-admin|wp-login\.php|wp-content|wp-includes|xmlrpc\.php|phpmyadmin|pma|cgi-bin|vendor/phpunit) {
    access_log off;
    return 444;
}

# Spring/Next.js 서비스에서 사용하지 않는 스크립트·백업 확장자 차단
location ~* \.(php|asp|aspx|jsp|cgi|bak|old|sql|ini|sh|env)$ {
    access_log off;
    return 444;
}
