/* ==========================================================================
   Web 前台商城原生交互脚本（零外部依赖）
   涵盖：亮暗主题切换、首页公告弹窗记忆、卡面正反切换、数量步进器、
   下单确认书门控、倒计时、一键复制/下载卡密、待支付订单状态自动轮询
   ========================================================================== */
(function () {
    "use strict";

    var THEME_STORAGE_KEY = "tg_shop_theme";

    /* ---------- 1. 轻提示 Toast ---------- */
    var toastTimer = null;
    function showToast(message) {
        var el = document.getElementById("gtToast");
        if (!el) {
            return;
        }
        el.textContent = message;
        el.classList.add("is-visible");
        if (toastTimer) {
            clearTimeout(toastTimer);
        }
        toastTimer = setTimeout(function () {
            el.classList.remove("is-visible");
        }, 2200);
    }

    /* ---------- 2. 亮/暗主题切换 ---------- */
    function initThemeToggle() {
        var toggles = document.querySelectorAll("[data-theme-toggle]");
        toggles.forEach(function (btn) {
            btn.addEventListener("click", function () {
                var root = document.documentElement;
                var isDark = root.classList.toggle("dark");
                try {
                    localStorage.setItem(THEME_STORAGE_KEY, isDark ? "dark" : "light");
                } catch (e) {
                    // 隐私模式禁用存储时忽略
                }
            });
        });
    }

    /* ---------- 3. 首页购物提示弹窗记忆 ---------- */
    function initNoticeModal() {
        var modal = document.getElementById("gtNoticeModal");
        if (!modal) {
            return;
        }
        var noticeId = modal.getAttribute("data-notice-id") || "default";
        var foreverKey = "tg_shop_notice_forever_" + noticeId;
        var todayKey = "tg_shop_notice_today_" + noticeId;
        var todayStr = new Date().toISOString().slice(0, 10);

        try {
            if (localStorage.getItem(foreverKey) === "1" || localStorage.getItem(todayKey) === todayStr) {
                return;
            }
        } catch (e) {
            // 忽略存储读取限制
        }

        modal.hidden = false;

        function closeModal() {
            modal.hidden = true;
        }

        modal.querySelectorAll("[data-notice-close]").forEach(function (btn) {
            btn.addEventListener("click", closeModal);
        });

        var muteTodayBtn = modal.querySelector("[data-notice-mute-today]");
        if (muteTodayBtn) {
            muteTodayBtn.addEventListener("click", function () {
                try {
                    localStorage.setItem(todayKey, todayStr);
                } catch (e) {}
                closeModal();
            });
        }

        var muteForeverBtn = modal.querySelector("[data-notice-mute-forever]");
        if (muteForeverBtn) {
            muteForeverBtn.addEventListener("click", function () {
                try {
                    localStorage.setItem(foreverKey, "1");
                } catch (e) {}
                closeModal();
            });
        }

        modal.addEventListener("click", function (ev) {
            if (ev.target === modal) {
                closeModal();
            }
        });
    }

    /* ---------- 4. 商品详情页：正反卡面切换、数量步进与下单前确认书 ---------- */
    function initProductDetail() {
        // 正面/背面缩略图切换
        var thumbBtns = document.querySelectorAll("[data-card-view-target]");
        if (thumbBtns.length > 0) {
            thumbBtns.forEach(function (btn) {
                btn.addEventListener("click", function () {
                    var targetId = btn.getAttribute("data-card-view-target");
                    document.querySelectorAll("[data-card-view-pane]").forEach(function (pane) {
                        pane.hidden = (pane.id !== targetId);
                    });
                    thumbBtns.forEach(function (b) {
                        b.classList.toggle("is-active", b === btn);
                    });
                });
            });
        }

        // 购买数量步进器
        var qtyInput = document.getElementById("detailQtyInput");
        if (qtyInput) {
            var minQty = parseInt(qtyInput.getAttribute("min") || "1", 10);
            var maxQty = parseInt(qtyInput.getAttribute("max") || "20", 10);
            var syncTargets = document.querySelectorAll("[data-sync-qty]");

            function syncQuantity(val) {
                var num = parseInt(val, 10);
                if (isNaN(num) || num < minQty) {
                    num = minQty;
                }
                if (num > maxQty) {
                    num = maxQty;
                }
                qtyInput.value = String(num);
                syncTargets.forEach(function (input) {
                    input.value = String(num);
                });
            }

            document.querySelectorAll("[data-qty-step]").forEach(function (btn) {
                btn.addEventListener("click", function () {
                    var delta = parseInt(btn.getAttribute("data-qty-step") || "0", 10);
                    syncQuantity((parseInt(qtyInput.value, 10) || minQty) + delta);
                });
            });

            qtyInput.addEventListener("change", function () {
                syncQuantity(qtyInput.value);
            });
        }

        // 下单前确认书勾选门控
        var agreeCheck = document.getElementById("preOrderConfirmCheck");
        var gatedBtns = document.querySelectorAll("[data-require-confirm]");
        var confirmBox = document.getElementById("preOrderConfirmBox");
        if (agreeCheck && gatedBtns.length > 0) {
            function updateGate() {
                var checked = agreeCheck.checked;
                gatedBtns.forEach(function (btn) {
                    btn.classList.toggle("is-disabled", !checked);
                });
            }
            agreeCheck.addEventListener("change", updateGate);
            updateGate();

            gatedBtns.forEach(function (btn) {
                btn.addEventListener("click", function (ev) {
                    if (!agreeCheck.checked) {
                        ev.preventDefault();
                        if (confirmBox) {
                            confirmBox.scrollIntoView({ behavior: "smooth", block: "center" });
                            confirmBox.classList.add("is-shake");
                            setTimeout(function () {
                                confirmBox.classList.remove("is-shake");
                            }, 900);
                        }
                        showToast("请先勾选「下单前确认书」后再购买");
                    }
                });
            });
        }
    }

    /* ---------- 5. 一键复制文本与下载卡密 ---------- */
    function copyText(text) {
        if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(text).then(function () {
                showToast("已复制到剪贴板");
            }).catch(function () {
                fallbackCopy(text);
            });
        } else {
            fallbackCopy(text);
        }
    }

    function fallbackCopy(text) {
        var ta = document.createElement("textarea");
        ta.value = text;
        ta.style.position = "fixed";
        ta.style.opacity = "0";
        document.body.appendChild(ta);
        ta.select();
        try {
            document.execCommand("copy");
            showToast("已复制到剪贴板");
        } catch (e) {
            showToast("复制失败，请手动选中复制");
        }
        document.body.removeChild(ta);
    }

    function initCopyAndDownload() {
        document.querySelectorAll("[data-copy-value]").forEach(function (btn) {
            btn.addEventListener("click", function () {
                var val = btn.getAttribute("data-copy-value") || "";
                if (val) {
                    copyText(val);
                }
            });
        });

        document.querySelectorAll("[data-copy-target]").forEach(function (btn) {
            btn.addEventListener("click", function () {
                var targetId = btn.getAttribute("data-copy-target");
                var targetEl = targetId ? document.getElementById(targetId) : null;
                if (targetEl) {
                    copyText(targetEl.textContent.trim());
                }
            });
        });

        document.querySelectorAll("[data-download-target]").forEach(function (btn) {
            btn.addEventListener("click", function () {
                var targetId = btn.getAttribute("data-download-target");
                var filename = btn.getAttribute("data-download-filename") || "card-keys.txt";
                var targetEl = targetId ? document.getElementById(targetId) : null;
                if (!targetEl) {
                    return;
                }
                var blob = new Blob([targetEl.textContent.trim() + "\n"], { type: "text/plain;charset=utf-8" });
                var url = URL.createObjectURL(blob);
                var a = document.createElement("a");
                a.href = url;
                a.download = filename;
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                URL.revokeObjectURL(url);
                showToast("卡密凭证已开始下载");
            });
        });
    }

    /* ---------- 6. 待支付订单倒计时与后台状态自动轮询 ---------- */
    function initOrderPollingAndCountdown() {
        var timerEl = document.querySelector("[data-remaining-seconds]");
        if (timerEl) {
            var remaining = parseInt(timerEl.getAttribute("data-remaining-seconds") || "0", 10);
            function renderTimer() {
                if (remaining <= 0) {
                    timerEl.textContent = "00:00";
                    return;
                }
                var mins = Math.floor(remaining / 60);
                var secs = remaining % 60;
                timerEl.textContent =
                    (mins < 10 ? "0" + mins : String(mins)) + ":" +
                    (secs < 10 ? "0" + secs : String(secs));
            }
            renderTimer();
            if (remaining > 0) {
                var tick = setInterval(function () {
                    remaining -= 1;
                    renderTimer();
                    if (remaining <= 0) {
                        clearInterval(tick);
                        window.location.reload();
                    }
                }, 1000);
            }
        }

        var pollEl = document.querySelector("[data-poll-status-url]");
        if (pollEl) {
            var pollUrl = pollEl.getAttribute("data-poll-status-url");
            if (pollUrl) {
                setInterval(function () {
                    fetch(pollUrl, { credentials: "same-origin", headers: { "Accept": "application/json" } })
                        .then(function (resp) { return resp.ok ? resp.json() : null; })
                        .then(function (data) {
                            if (data && data.authorized && data.terminalOrPaid) {
                                window.location.reload();
                            }
                        })
                        .catch(function () {
                            // 网络瞬断静默忽略，等待下一轮轮询
                        });
                }, 5000);
            }
        }
    }

    document.addEventListener("DOMContentLoaded", function () {
        initThemeToggle();
        initNoticeModal();
        initProductDetail();
        initCopyAndDownload();
        initOrderPollingAndCountdown();
    });
})();
