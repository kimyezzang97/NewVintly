(function () {
    const MAX_IMAGES = 10;
    const MAX_GENRES = 3;
    const DEFAULT_LAT = 37.566500;
    const DEFAULT_LON = 126.978000;

    const section = document.querySelector('section[data-kakao-key]');
    const kakaoKey = section ? (section.getAttribute('data-kakao-key') || '').trim() : '';

    const form = document.getElementById('vintageForm');
    const deleteForm = document.getElementById('deleteVintageForm');
    const btnSearchAddress = document.getElementById('btnSearchAddress');
    const btnRegeocode = document.getElementById('btnRegeocode');
    const stateInput = document.getElementById('state');
    const districtInput = document.getElementById('district');
    const detailAddrInput = document.getElementById('detailAddr');
    const latInput = document.getElementById('lat');
    const lonInput = document.getElementById('lon');
    const geocodeStatus = document.getElementById('geocodeStatus');
    const mapContainer = document.getElementById('vintageMapPreview');

    const fileInput = document.getElementById('images');
    const previewGrid = document.getElementById('newImagePreviewGrid');
    const counterBadge = document.getElementById('imageCounterBadge');
    const validationAlert = document.getElementById('imageValidationAlert');
    const submitBtn = document.getElementById('btnSubmitVintage');
    const remainCheckboxes = Array.from(document.querySelectorAll('.remain-img-checkbox'));
    const thumbRadios = Array.from(document.querySelectorAll('.thumb-radio'));
    const genreCheckboxes = Array.from(document.querySelectorAll('.genre-checkbox'));
    const genreCounterBadge = document.getElementById('genreCounterBadge');
    const genreLimitHint = document.getElementById('genreLimitHint');

    let isDirty = false;
    let selectedFiles = [];
    let kakaoMap = null;
    let kakaoMarker = null;

    function markDirty() {
        isDirty = true;
    }

    // ------------------------------------------------------------------
    // 1. 이탈 경고 (수정 중 실수로 뒤로/취소/탭 닫기 방지)
    // ------------------------------------------------------------------
    if (form) {
        form.addEventListener('input', markDirty);
        form.addEventListener('change', markDirty);
        form.addEventListener('submit', function () {
            isDirty = false;
        });
    }
    if (deleteForm) {
        deleteForm.addEventListener('submit', function () {
            isDirty = false;
        });
    }

    window.addEventListener('beforeunload', function (e) {
        if (!isDirty) return;
        e.preventDefault();
        e.returnValue = '';
    });

    document.querySelectorAll('.js-leave-guard').forEach(function (el) {
        el.addEventListener('click', function (e) {
            if (isDirty && !confirm('수정 중인 내용이 저장되지 않습니다. 이동하시겠습니까?')) {
                e.preventDefault();
            } else {
                isDirty = false;
            }
        });
    });

    // ------------------------------------------------------------------
    // 2. 카카오맵 미리보기 + 핀 드래그/클릭 보정 + Geocoder 좌표 조회
    // ------------------------------------------------------------------
    function initKakaoMap() {
        if (!kakaoKey || !mapContainer || typeof kakao === 'undefined' || !kakao.maps) {
            return;
        }
        kakao.maps.load(function () {
            const initLat = parseFloat(latInput.value);
            const initLon = parseFloat(lonInput.value);
            const hasCoords = !Number.isNaN(initLat) && !Number.isNaN(initLon);
            const center = new kakao.maps.LatLng(hasCoords ? initLat : DEFAULT_LAT, hasCoords ? initLon : DEFAULT_LON);

            kakaoMap = new kakao.maps.Map(mapContainer, {
                center: center,
                level: hasCoords ? 3 : 7
            });
            kakaoMarker = new kakao.maps.Marker({
                position: center,
                draggable: true
            });
            kakaoMarker.setMap(kakaoMap);

            kakao.maps.event.addListener(kakaoMarker, 'dragend', function () {
                const pos = kakaoMarker.getPosition();
                latInput.value = pos.getLat().toFixed(6);
                lonInput.value = pos.getLng().toFixed(6);
                markDirty();
                setGeocodeMessage('text-success', '핀 위치로 위도·경도가 보정되었습니다.');
            });

            kakao.maps.event.addListener(kakaoMap, 'click', function (mouseEvent) {
                const pos = mouseEvent.latLng;
                kakaoMarker.setPosition(pos);
                latInput.value = pos.getLat().toFixed(6);
                lonInput.value = pos.getLng().toFixed(6);
                markDirty();
                setGeocodeMessage('text-success', '클릭한 위치로 위도·경도가 보정되었습니다.');
            });
        });
    }

    function moveMapMarker(lat, lon) {
        if (!kakaoMap || !kakaoMarker || typeof kakao === 'undefined' || !kakao.maps) {
            return;
        }
        if (Number.isNaN(lat) || Number.isNaN(lon) || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            return;
        }
        const pos = new kakao.maps.LatLng(lat, lon);
        kakaoMarker.setPosition(pos);
        kakaoMap.setCenter(pos);
        if (kakaoMap.getLevel() > 4) {
            kakaoMap.setLevel(3);
        }
    }

    function setGeocodeMessage(colorClass, text) {
        if (geocodeStatus) {
            geocodeStatus.innerHTML = '<span class="' + colorClass + '">' + text + '</span>';
        }
    }

    function geocodeAddress(address) {
        if (!address || !address.trim()) {
            setGeocodeMessage('text-warning', '먼저 주소를 입력해 주세요.');
            return;
        }
        if (!kakaoKey || typeof kakao === 'undefined' || !kakao.maps) {
            setGeocodeMessage('text-primary', '주소가 입력되었습니다. 위도(lat)·경도(lon)를 확인해 주세요.');
            return;
        }
        kakao.maps.load(function () {
            const geocoder = new kakao.maps.services.Geocoder();
            geocoder.addressSearch(address, function (result, status) {
                if (status === kakao.maps.services.Status.OK && result.length > 0) {
                    const lat = Number(result[0].y);
                    const lon = Number(result[0].x);
                    latInput.value = lat.toFixed(6);
                    lonInput.value = lon.toFixed(6);
                    moveMapMarker(lat, lon);
                    markDirty();
                    setGeocodeMessage('text-success', '주소 및 위도·경도 좌표가 자동으로 입력되었습니다.');
                } else {
                    setGeocodeMessage('text-warning', '입력한 주소의 좌표를 찾지 못했습니다. 지도를 클릭하거나 위도·경도를 직접 입력해 주세요.');
                }
            });
        });
    }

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
                    markDirty();
                    detailAddrInput.focus();

                    geocodeAddress(fullAddr);
                }
            }).open();
        });
    }

    if (btnRegeocode) {
        btnRegeocode.addEventListener('click', function () {
            const combined = [stateInput.value, districtInput.value, detailAddrInput.value]
                .map(function (v) { return (v || '').trim(); })
                .filter(Boolean)
                .join(' ');
            geocodeAddress(combined);
        });
    }

    [latInput, lonInput].forEach(function (input) {
        if (!input) return;
        input.addEventListener('change', function () {
            moveMapMarker(parseFloat(latInput.value), parseFloat(lonInput.value));
        });
    });

    initKakaoMap();

    // ------------------------------------------------------------------
    // 3. 기존 이미지 유지/삭제 토글 + 대표 이미지 라디오 동기화
    // ------------------------------------------------------------------
    function syncThumbnailBadges() {
        const checkedRadio = thumbRadios.find(function (r) { return r.checked && !r.disabled; });
        thumbRadios.forEach(function (radio) {
            const card = radio.closest('.existing-img-card');
            const badge = card ? card.querySelector('.thumb-badge') : null;
            if (badge) {
                badge.classList.toggle('d-none', radio !== checkedRadio);
            }
        });
    }

    function ensureValidThumbnailRadio() {
        const activeChecked = thumbRadios.find(function (r) { return r.checked && !r.disabled; });
        if (!activeChecked) {
            const firstEnabled = thumbRadios.find(function (r) { return !r.disabled; });
            if (firstEnabled) {
                firstEnabled.checked = true;
            }
        }
        syncThumbnailBadges();
    }

    remainCheckboxes.forEach(function (cb) {
        function syncCard() {
            const card = cb.closest('.existing-img-card');
            const label = card ? card.querySelector('.remain-img-label') : null;
            const radio = card ? card.querySelector('.thumb-radio') : null;
            if (card) {
                card.classList.toggle('marked-delete', !cb.checked);
            }
            if (label) {
                label.textContent = cb.checked ? '유지' : '삭제 예정';
            }
            if (radio) {
                radio.disabled = !cb.checked;
                if (!cb.checked && radio.checked) {
                    radio.checked = false;
                }
            }
            ensureValidThumbnailRadio();
            updateImageCounter();
        }
        cb.addEventListener('change', syncCard);
        syncCard();
    });

    thumbRadios.forEach(function (radio) {
        radio.addEventListener('change', syncThumbnailBadges);
    });
    syncThumbnailBadges();

    // ------------------------------------------------------------------
    // 4. 새 이미지 누적 선택(DataTransfer) + 개별 삭제(×) + 1~10장 검증
    // ------------------------------------------------------------------
    function syncFileInputFromArray() {
        if (!fileInput || typeof DataTransfer === 'undefined') return;
        const dt = new DataTransfer();
        selectedFiles.forEach(function (f) { dt.items.add(f); });
        fileInput.files = dt.files;
    }

    function renderNewImagePreviews() {
        if (!previewGrid) return;
        previewGrid.innerHTML = '';

        selectedFiles.forEach(function (file, idx) {
            const col = document.createElement('div');
            col.className = 'col-6 col-sm-4 col-lg-6';

            const wrapper = document.createElement('div');
            wrapper.className = 'border rounded-2 overflow-hidden bg-light position-relative';

            const removeBtn = document.createElement('button');
            removeBtn.type = 'button';
            removeBtn.className = 'btn btn-danger btn-sm position-absolute top-0 end-0 m-1 py-0 px-1 lh-sm new-img-remove-btn';
            removeBtn.setAttribute('aria-label', '이미지 제거');
            removeBtn.innerHTML = '&times;';
            removeBtn.addEventListener('click', function () {
                selectedFiles.splice(idx, 1);
                syncFileInputFromArray();
                markDirty();
                renderNewImagePreviews();
            });

            const img = document.createElement('img');
            img.className = 'w-100 existing-img-preview';
            img.alt = file.name;
            img.src = URL.createObjectURL(file);
            img.onload = function () { URL.revokeObjectURL(img.src); };

            const caption = document.createElement('div');
            caption.className = 'px-2 py-1 small text-truncate text-muted bg-white';
            caption.textContent = file.name;

            wrapper.appendChild(removeBtn);
            wrapper.appendChild(img);
            wrapper.appendChild(caption);
            col.appendChild(wrapper);
            previewGrid.appendChild(col);
        });

        updateImageCounter();
    }

    if (fileInput) {
        fileInput.addEventListener('change', function () {
            const newlyPicked = Array.from(fileInput.files || []);
            newlyPicked.forEach(function (file) {
                const duplicated = selectedFiles.some(function (existing) {
                    return existing.name === file.name
                        && existing.size === file.size
                        && existing.lastModified === file.lastModified;
                });
                if (!duplicated) {
                    selectedFiles.push(file);
                }
            });
            syncFileInputFromArray();
            markDirty();
            renderNewImagePreviews();
        });
    }

    function updateImageCounter() {
        const keptCount = remainCheckboxes.filter(function (cb) { return cb.checked; }).length;
        const newCount = selectedFiles.length;
        const total = keptCount + newCount;

        if (counterBadge) {
            if (total === 0) {
                counterBadge.textContent = '0 / ' + MAX_IMAGES + '장 (최소 1장 필요)';
                counterBadge.className = 'badge text-bg-danger';
            } else if (total > MAX_IMAGES) {
                counterBadge.textContent = total + ' / ' + MAX_IMAGES + '장 (10장 초과)';
                counterBadge.className = 'badge text-bg-danger';
            } else {
                counterBadge.textContent = total + ' / ' + MAX_IMAGES + '장';
                counterBadge.className = 'badge text-bg-success';
            }
        }

        if (validationAlert) {
            if (total === 0) {
                validationAlert.textContent = '매장 이미지는 최소 1장 이상 유지하거나 새로 선택해야 저장할 수 있습니다.';
                validationAlert.classList.remove('d-none');
            } else if (total > MAX_IMAGES) {
                validationAlert.textContent = '이미지는 유지·신규 합산 최대 ' + MAX_IMAGES + '장까지만 등록할 수 있습니다.';
                validationAlert.classList.remove('d-none');
            } else {
                validationAlert.classList.add('d-none');
            }
        }

        if (submitBtn) {
            submitBtn.disabled = (total === 0 || total > MAX_IMAGES);
        }
    }

    updateImageCounter();

    // ------------------------------------------------------------------
    // 5. 매장 장르 최대 3개 선택 제한
    // ------------------------------------------------------------------
    function syncGenreSelection() {
        if (genreCheckboxes.length === 0) return;
        const checkedCount = genreCheckboxes.filter(function (cb) { return cb.checked; }).length;
        const atLimit = checkedCount >= MAX_GENRES;

        genreCheckboxes.forEach(function (cb) {
            cb.disabled = !cb.checked && atLimit;
        });

        if (genreCounterBadge) {
            genreCounterBadge.textContent = checkedCount + ' / ' + MAX_GENRES;
            genreCounterBadge.className = checkedCount > MAX_GENRES
                ? 'badge text-bg-danger'
                : (checkedCount > 0 ? 'badge text-bg-success' : 'badge text-bg-secondary');
        }
        if (genreLimitHint) {
            genreLimitHint.textContent = atLimit
                ? '최대 ' + MAX_GENRES + '개 선택 완료 (변경하려면 선택된 장르를 먼저 해제하세요)'
                : '최대 ' + MAX_GENRES + '개까지 선택할 수 있습니다.';
        }
    }

    genreCheckboxes.forEach(function (cb) {
        cb.addEventListener('change', function () {
            const checkedCount = genreCheckboxes.filter(function (item) { return item.checked; }).length;
            if (checkedCount > MAX_GENRES) {
                cb.checked = false;
            }
            syncGenreSelection();
        });
    });

    syncGenreSelection();
})();
