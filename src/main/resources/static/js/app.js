(function () {
    'use strict';

    function getCsrfHeaders() {
        const tokenMeta = document.querySelector('meta[name="_csrf"]');
        const headerMeta = document.querySelector('meta[name="_csrf_header"]');
        if (tokenMeta && headerMeta) {
            return { [headerMeta.getAttribute('content')]: tokenMeta.getAttribute('content') };
        }
        return {};
    }

    function formatVnd(num) {
        const n = Number(num || 0);
        return n.toLocaleString('vi-VN') + 'đ';
    }

    function escapeHtml(str) {
        const div = document.createElement('div');
        div.textContent = str == null ? '' : String(str);
        return div.innerHTML;
    }

    // 1. Toast Notification
    window.showToast = function (message, type) {
        const container = document.getElementById('toastContainer');
        if (!container || !message) return;
        const kind = type === 'error' ? 'toast-error' : (type === 'info' ? 'toast-info' : 'toast-success');
        const toast = document.createElement('div');
        toast.className = 'toast ' + kind;
        toast.innerHTML = '<span>' + escapeHtml(message) + '</span><button type="button" class="toast-close" aria-label="Đóng">&times;</button>';
        toast.querySelector('.toast-close').addEventListener('click', function () {
            toast.remove();
        });
        container.appendChild(toast);
        setTimeout(function () {
            if (toast.parentNode) toast.remove();
        }, 4200);
    };

    // Show toast for server flash messages if present
    const flashEl = document.getElementById('flashAlerts');
    if (flashEl) {
        const okMsg = flashEl.getAttribute('data-flash-success');
        const errMsg = flashEl.getAttribute('data-flash-error');
        if (okMsg) window.showToast(okMsg, 'success');
        if (errMsg) window.showToast(errMsg, 'error');
    }

    // 2. Navbar Mobile Toggle & User Dropdown
    const navToggle = document.getElementById('navToggle');
    const navLinks = document.getElementById('navLinks');
    if (navToggle && navLinks) {
        navToggle.addEventListener('click', function () {
            const opened = navLinks.classList.toggle('open');
            navToggle.setAttribute('aria-expanded', String(opened));
        });
    }

    const userDropdown = document.getElementById('userDropdown');
    const userDropdownBtn = document.getElementById('userDropdownBtn');
    if (userDropdown && userDropdownBtn) {
        userDropdownBtn.addEventListener('click', function (e) {
            e.stopPropagation();
            const opened = userDropdown.classList.toggle('open');
            userDropdownBtn.setAttribute('aria-expanded', String(opened));
        });
        document.addEventListener('click', function (e) {
            if (!userDropdown.contains(e.target)) {
                userDropdown.classList.remove('open');
                userDropdownBtn.setAttribute('aria-expanded', 'false');
            }
        });
        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') {
                userDropdown.classList.remove('open');
                userDropdownBtn.setAttribute('aria-expanded', 'false');
            }
        });
    }

    // 3. Anti double-submit on standard POST forms
    document.querySelectorAll('form[method="post"]').forEach(function (form) {
        if (form.classList.contains('js-add-to-cart') || form.id === 'chatSendForm') return;
        form.addEventListener('submit', function () {
            const btn = form.querySelector('button[type="submit"]');
            if (btn && !btn.disabled) {
                setTimeout(function () {
                    btn.disabled = true;
                    btn.classList.add('is-loading');
                }, 0);
            }
        });
    });

    // 4. AJAX Add-to-Cart
    document.querySelectorAll('.js-add-to-cart').forEach(function (form) {
        form.addEventListener('submit', async function (e) {
            e.preventDefault();
            const btn = form.querySelector('button[type="submit"]');
            const comicIdInput = form.querySelector('input[name="comicId"]');
            const qtyInput = form.querySelector('input[name="quantity"]');
            if (!comicIdInput) return;

            if (btn) btn.disabled = true;
            try {
                const params = new URLSearchParams();
                params.append('comicId', comicIdInput.value);
                params.append('quantity', qtyInput ? qtyInput.value : '1');
                const resp = await fetch('/api/cart/add', {
                    method: 'POST',
                    headers: Object.assign({ 'Content-Type': 'application/x-www-form-urlencoded' }, getCsrfHeaders()),
                    body: params.toString()
                });
                if (resp.redirected && resp.url.includes('/auth/login')) {
                    window.location.href = resp.url;
                    return;
                }
                const data = await resp.json();
                if (resp.ok && data.success) {
                    const badge = document.getElementById('navCartCount');
                    if (badge) {
                        badge.textContent = data.cartCount;
                        badge.style.display = data.cartCount > 0 ? '' : 'none';
                    }
                    window.showToast(data.message, 'success');
                } else {
                    window.showToast((data && data.message) || 'Không thể thêm vào giỏ hàng.', 'error');
                }
            } catch (err) {
                window.showToast('Lỗi kết nối khi thêm vào giỏ hàng.', 'error');
            } finally {
                if (btn) btn.disabled = false;
            }
        });
    });

    // 5. Unread Notifications Badge Polling (20s)
    if (document.getElementById('navAuthUser')) {
        setInterval(async function () {
            try {
                const resp = await fetch('/api/notifications/unread-count');
                if (!resp.ok) return;
                const data = await resp.json();
                const badge = document.getElementById('navUnreadNotif');
                if (badge && typeof data.unreadCount === 'number') {
                    badge.textContent = data.unreadCount;
                    badge.style.display = data.unreadCount > 0 ? '' : 'none';
                }
            } catch (_) {}
        }, 20000);
    }

    // 6. Auction Countdown & Live State Polling
    const countdownEl = document.getElementById('auctionCountdown');
    if (countdownEl) {
        function updateCountdown() {
            const endRaw = countdownEl.getAttribute('data-countdown-end');
            if (!endRaw) return;
            const endMs = new Date(endRaw).getTime();
            const diff = endMs - Date.now();
            if (isNaN(diff)) return;
            if (diff <= 0) {
                countdownEl.textContent = '⏳ Đã hết giờ (chờ chốt phiên)';
                countdownEl.classList.add('countdown-urgent');
                return;
            }
            const totalSec = Math.floor(diff / 1000);
            const days = Math.floor(totalSec / 86400);
            const hrs = Math.floor((totalSec % 86400) / 3600);
            const mins = Math.floor((totalSec % 3600) / 60);
            const secs = totalSec % 60;
            const pad = function (v) { return String(v).padStart(2, '0'); };
            countdownEl.textContent = '⏱ Còn ' + (days > 0 ? days + ' ngày ' : '') + pad(hrs) + ':' + pad(mins) + ':' + pad(secs);
            if (totalSec < 3600) {
                countdownEl.classList.add('countdown-urgent');
            }
        }
        updateCountdown();
        setInterval(updateCountdown, 1000);
    }

    const auctionPollWrap = document.querySelector('[data-auction-poll-id]');
    if (auctionPollWrap) {
        const auctionId = auctionPollWrap.getAttribute('data-auction-poll-id');
        setInterval(async function () {
            try {
                const resp = await fetch('/api/auctions/' + encodeURIComponent(auctionId) + '/state');
                if (!resp.ok) return;
                const data = await resp.json();
                const bidEl = document.getElementById('auctionCurrentBid');
                if (bidEl && data.currentBid != null) {
                    bidEl.textContent = formatVnd(data.currentBid);
                }
                const statusEl = document.getElementById('auctionStatusBadge');
                if (statusEl && data.statusLabel) {
                    statusEl.textContent = data.statusLabel;
                }
                const leaderWrap = document.getElementById('auctionLeaderWrap');
                const leaderName = document.getElementById('auctionLeaderName');
                if (leaderWrap && leaderName && data.highestBidderName) {
                    leaderName.textContent = data.highestBidderName;
                    leaderWrap.style.display = '';
                }
                const countEl = document.getElementById('auctionBidCount');
                if (countEl && data.bidCount != null) {
                    countEl.textContent = data.bidCount;
                }
                const bidsBody = document.getElementById('auctionBidsBody');
                const bidsEmpty = document.getElementById('auctionBidsEmpty');
                const bidsWrap = document.getElementById('auctionBidsTableWrap');
                if (bidsBody && Array.isArray(data.bids) && data.bids.length > 0) {
                    if (bidsEmpty) bidsEmpty.style.display = 'none';
                    if (bidsWrap) bidsWrap.style.display = '';
                    bidsBody.innerHTML = data.bids.map(function (b) {
                        return '<tr><td style="font-weight:700;">' + escapeHtml(b.bidderName) + '</td>' +
                            '<td style="font-weight:900;color:var(--red);">' + formatVnd(b.amount) + '</td>' +
                            '<td>' + escapeHtml(b.createdAt) + '</td></tr>';
                    }).join('');
                }
            } catch (_) {}
        }, 5000);
    }

    // 7. Live Chat Polling & AJAX Send
    const chatBox = document.getElementById('chatBox');
    const chatSendForm = document.getElementById('chatSendForm');
    if (chatBox && chatBox.getAttribute('data-chat-room-id')) {
        const roomId = chatBox.getAttribute('data-chat-room-id');

        function renderChatMessages(messages) {
            if (!Array.isArray(messages) || messages.length === 0) return;
            const atBottom = chatBox.scrollHeight - chatBox.scrollTop - chatBox.clientHeight < 60;
            chatBox.innerHTML = messages.map(function (m) {
                return '<div class="msg-bubble ' + (m.mine ? 'msg-mine' : 'msg-other') + '">' +
                    '<div style="font-size:0.75rem;font-weight:800;opacity:0.85;">' + escapeHtml(m.senderName) + '</div>' +
                    '<div>' + escapeHtml(m.content) + '</div>' +
                    '<div style="font-size:0.7rem;opacity:0.75;text-align:right;margin-top:0.2rem;">' + escapeHtml(m.time) + '</div>' +
                    '</div>';
            }).join('');
            if (atBottom) chatBox.scrollTop = chatBox.scrollHeight;
        }

        setInterval(async function () {
            try {
                const resp = await fetch('/api/chat/' + encodeURIComponent(roomId) + '/messages');
                if (!resp.ok) return;
                const data = await resp.json();
                renderChatMessages(data.messages);
            } catch (_) {}
        }, 4000);

        if (chatSendForm) {
            chatSendForm.addEventListener('submit', async function (e) {
                e.preventDefault();
                const input = document.getElementById('chatInput');
                if (!input || !input.value.trim()) return;
                const text = input.value.trim();
                input.value = '';
                try {
                    const params = new URLSearchParams();
                    params.append('content', text);
                    const resp = await fetch('/api/chat/' + encodeURIComponent(roomId) + '/messages', {
                        method: 'POST',
                        headers: Object.assign({ 'Content-Type': 'application/x-www-form-urlencoded' }, getCsrfHeaders()),
                        body: params.toString()
                    });
                    if (resp.ok) {
                        const data = await resp.json();
                        renderChatMessages(data.messages);
                        chatBox.scrollTop = chatBox.scrollHeight;
                    }
                } catch (_) {
                    window.showToast('Không thể gửi tin nhắn.', 'error');
                }
            });
        }
    }

    // 8. Cover Image Upload & URL Preview
    const coverFileInput = document.getElementById('coverFileInput');
    const coverUrlInput = document.getElementById('coverUrlInput');
    const coverPreviewImg = document.getElementById('coverPreviewImg');
    if (coverPreviewImg) {
        if (coverFileInput) {
            coverFileInput.addEventListener('change', function () {
                const file = coverFileInput.files && coverFileInput.files[0];
                if (!file) return;
                const reader = new FileReader();
                reader.onload = function (ev) {
                    coverPreviewImg.src = ev.target.result;
                };
                reader.readAsDataURL(file);
            });
        }
        if (coverUrlInput) {
            coverUrlInput.addEventListener('input', function () {
                if (coverFileInput && coverFileInput.files && coverFileInput.files.length > 0) return;
                const val = coverUrlInput.value.trim();
                coverPreviewImg.src = val || '/assets/create-comics/comic-1.jpg';
            });
        }
    }
})();
