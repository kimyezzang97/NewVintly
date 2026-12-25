(function () {
    const MAX_IMAGES = 10;

    const section = document.querySelector('section[data-kakao-key]');
    const kakaoKey = section ? (section.getAttribute('data-kakao-key') || '').trim() : '';

    const btnSearchAddress = document.getElementById('btnSearchAddress');
    const stateInput = document.getElementById('state');
    const districtInput = document.getElementById('district');
    const detailAddrInput = document.getElementById('detailAddr');
    const latInput = document.getElementById('lat');
    const lonInput = document.getElementById('lon');
    const geocodeStatus = document.getElementById('geocodeStatus');

    const fileInput = document.getElementById('images');
    const previewGrid = document.getElementById('newImagePreviewGrid');
    const counterBadge = document.getElementById('imageCounterBadge');
    const submitBtn = document.getElementById('btnSubmitVintage');
    const remainCheckboxes = Array.from(document.querySelectorAll('.remain-img-checkbox'));

    // 1. 카카오(구 다음) 우편번호 검색 + 카카오맵 좌표 자동 변환
    if (btnSearchAddress) {
        btnSearchAddress.addEventListener('click', function () {
            const PostcodeCtor = (window.kakao && window.kakao.Postcode)
                || (window.daum && window.daum.Postcode);
            if (!PostcodeCtor) {
                alert('우편번호 검색 스크립트를 불러오지 못했습니다. 네트워크를 확인해 주세요.');
                return;
            }
            new PostcodeCtor({
                oncomplete: function (data) {
                    const fullAddr = data.roadAddress || data.jibunAddress || '';
                    const sido = data.sido || '';
                    const sigungu = data.sigungu || '';

                    // 전체 주소에서 앞의 시/도 + 구/시 부분을 제거해 상세주소만 깔끔하게 분리
                    let remainder = fullAddr;
                    if (sido && remainder.startsWith(sido)) {
                        remainder = remainder.slice(sido.length).trim();
                    }
                    if (sigungu && remainder.startsWith(sigungu)) {
                        remainder = remainder.slice(sigungu.length).trim();
                    }

                    stateInput.value = sido;
                    districtInput.value = sigungu;
                    detailAddrInput.value = remainder;
                    detailAddrInput.focus();

                    geocodeAddress(fullAddr);
                }
            }).open();
        });
    }

    function geocodeAddress(address) {
        if (!kakaoKey || typeof kakao === 'undefined' || !kakao.maps) {
            if (geocodeStatus) {
                geocodeStatus.innerHTML = '<span class="text-primary">주소가 입력되었습니다. 위도(lat)·경도(lon)를 확인해 주세요.</span>';
            }
            return;
        }
        kakao.maps.load(function () {
            const geocoder = new kakao.maps.services.Geocoder();
            geocoder.addressSearch(address, function (result, status) {
                if (status === kakao.maps.services.Status.OK && result.length > 0) {
                    latInput.value = Number(result[0].y).toFixed(6);
                    lonInput.value = Number(result[0].x).toFixed(6);
                    if (geocodeStatus) {
                        geocodeStatus.innerHTML = '<span class="text-success">주소 및 위도/경도 좌표가 자동으로 입력되었습니다.</span>';
                    }
                } else if (geocodeStatus) {
                    geocodeStatus.innerHTML = '<span class="text-warning">좌표를 자동 조회하지 못했습니다. 위도/경도를 직접 입력해 주세요.</span>';
                }
            });
        });
    }

    // 2. 기존 이미지 유지/삭제 토글 UI 및 총 개수 계산
    function updateImageCounter() {
        const keptCount = remainCheckboxes.filter(cb => cb.checked).length;
        const newCount = fileInput && fileInput.files ? fileInput.files.length : 0;
        const total = keptCount + newCount;

        if (counterBadge) {
            counterBadge.textContent = total + ' / ' + MAX_IMAGES + '장';
            counterBadge.className = total > MAX_IMAGES
                ? 'badge text-bg-danger'
                : (total > 0 ? 'badge text-bg-success' : 'badge text-bg-secondary');
        }
        if (submitBtn) {
            submitBtn.disabled = total > MAX_IMAGES;
        }
    }

    remainCheckboxes.forEach(function (cb) {
        function syncCardStyle() {
            const card = cb.closest('.existing-img-card');
            const label = card ? card.querySelector('.remain-img-label') : null;
            if (card) {
                card.classList.toggle('marked-delete', !cb.checked);
            }
            if (label) {
                label.textContent = cb.checked ? '유지' : '삭제 예정';
            }
            updateImageCounter();
        }
        cb.addEventListener('change', syncCardStyle);
        syncCardStyle();
    });

    // 3. 신규 이미지 선택 시 클라이언트 썸네일 미리보기
    if (fileInput && previewGrid) {
        fileInput.addEventListener('change', function () {
            previewGrid.innerHTML = '';
            const files = Array.from(fileInput.files || []);
            files.forEach(function (file) {
                const col = document.createElement('div');
                col.className = 'col-4 col-sm-3 col-lg-4';

                const wrapper = document.createElement('div');
                wrapper.className = 'border rounded-2 overflow-hidden bg-light';

                const img = document.createElement('img');
                img.className = 'w-100 existing-img-preview';
                img.alt = file.name;
                img.src = URL.createObjectURL(file);
                img.onload = function () { URL.revokeObjectURL(img.src); };

                const caption = document.createElement('div');
                caption.className = 'px-1 py-1 small text-truncate text-muted bg-white';
                caption.textContent = file.name;

                wrapper.appendChild(img);
                wrapper.appendChild(caption);
                col.appendChild(wrapper);
                previewGrid.appendChild(col);
            });
            updateImageCounter();
        });
    }

    updateImageCounter();
})();
