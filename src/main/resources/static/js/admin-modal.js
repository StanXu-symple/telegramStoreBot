/**
 * 管理端通用弹框交互控制器（无外部依赖，兼容离线/内网部署环境）。
 * 负责：
 * 1. 弹框的打开、关闭、ESC 快捷键、遮罩点击关闭与焦点定位；
 * 2. 分类、商品、公告三个管理页的新增/编辑弹框数据回填与表单重置；
 * 3. 删除、广播推送、导入测试数据等危险/确认操作的统一二次确认弹框（复用 CSRF 表单提交）；
 * 4. 兼容携带 editId 直链进入页面时的自动弹框展开。
 */
(function () {
    'use strict';

    /**
     * 打开指定弹框并锁定页面背景滚动。
     *
     * @param {HTMLElement|null} modal 弹框遮罩容器
     */
    function openModal(modal) {
        if (!modal) {
            return;
        }
        modal.hidden = false;
        modal.setAttribute('aria-hidden', 'false');
        document.body.classList.add('modal-open');

        // 延迟一帧聚焦到当前可见面板内第一个可编辑控件，提升键盘操作体验
        window.requestAnimationFrame(function () {
            var candidates = modal.querySelectorAll(
                'input:not([type="hidden"]):not([type="checkbox"]):not([disabled]), select:not([disabled]), textarea:not([disabled])'
            );
            var visibleInput = null;
            for (var i = 0; i < candidates.length; i++) {
                if (!candidates[i].closest('[hidden]') && candidates[i].offsetParent !== null) {
                    visibleInput = candidates[i];
                    break;
                }
            }
            if (visibleInput) {
                visibleInput.focus();
            } else {
                var submitBtn = modal.querySelector('button[type="submit"]');
                if (submitBtn) {
                    submitBtn.focus();
                }
            }
        });
    }

    /**
     * 关闭指定弹框；当页面上不再有可见弹框时恢复背景滚动。
     *
     * @param {HTMLElement|null} modal 弹框遮罩容器
     */
    function closeModal(modal) {
        if (!modal || modal.hidden) {
            return;
        }
        modal.hidden = true;
        modal.setAttribute('aria-hidden', 'true');

        var remaining = document.querySelectorAll('.modal-backdrop:not([hidden])');
        if (remaining.length === 0) {
            document.body.classList.remove('modal-open');
        }
    }

    /**
     * 读取元素 data-* 属性并确保缺省时返回空字符串。
     */
    function readAttr(el, name) {
        var val = el.getAttribute(name);
        return val === null ? '' : val;
    }

    /**
     * 切换指定 Tab 分组容器内的激活标签与对应面板（支持外层主 Tab 与内层子 Tab 嵌套互不干扰）。
     *
     * @param {HTMLElement|null} groupEl Tab 容器元素（带 data-tab-group 属性）
     * @param {string} targetName        目标 Tab 标识
     * @param {boolean} updateHash       是否同步更新 URL Hash
     */
    function activateTab(groupEl, targetName, updateHash) {
        if (!groupEl || !targetName) {
            return;
        }
        var groupName = readAttr(groupEl, 'data-tab-group');
        var buttons = groupEl.querySelectorAll('[data-tab-target]');
        var matched = false;

        buttons.forEach(function (btn) {
            // 只操作直属于当前 Tab 组的按钮，避免外层切换影响内层子 Tab
            if (btn.closest('[data-tab-group]') !== groupEl) {
                return;
            }
            var isTarget = readAttr(btn, 'data-tab-target') === targetName;
            if (isTarget) {
                matched = true;
            }
            btn.classList.toggle('is-active', isTarget);
            btn.setAttribute('aria-selected', isTarget ? 'true' : 'false');
        });
        if (!matched) {
            return;
        }

        var panels = groupEl.querySelectorAll('[data-tab-panel]');
        panels.forEach(function (panel) {
            if (panel.closest('[data-tab-group]') !== groupEl) {
                return;
            }
            var isTarget = readAttr(panel, 'data-tab-panel') === targetName;
            panel.hidden = !isTarget;
        });

        // 同步隐藏表单字段（例如支付子 Tab 标识，保存后自动停留在当前子 Tab）
        var syncSelector = readAttr(groupEl, 'data-tab-sync-input');
        if (syncSelector) {
            var syncInput = document.querySelector(syncSelector);
            if (syncInput) {
                syncInput.value = targetName;
            }
        }

        if (updateHash && readAttr(groupEl, 'data-tab-hash-sync') === 'true' && window.history && window.history.replaceState) {
            window.history.replaceState(null, '', '#tab-' + groupName + '-' + targetName);
        }
    }

    /**
     * 同步指定图标选择器容器内的预览框与预设高亮状态。
     *
     * @param {HTMLElement|null} pickerEl 图标选择器容器（带 data-icon-picker 属性）
     * @param {string} rawIcon            当前输入框文本
     */
    function syncIconPicker(pickerEl, rawIcon) {
        if (!pickerEl) {
            return;
        }
        var defaultIcon = readAttr(pickerEl, 'data-default-icon') || '📦';
        var preview = pickerEl.querySelector('[data-icon-preview]');
        var trimmed = rawIcon ? rawIcon.trim() : '';
        var effective = trimmed || defaultIcon;
        if (preview) {
            preview.textContent = effective;
        }
        var options = pickerEl.querySelectorAll('.icon-option');
        options.forEach(function (option) {
            var symbol = readAttr(option, 'data-icon-value');
            option.classList.toggle('is-selected', symbol === effective);
        });
    }

    /**
     * 按分组标签过滤指定图标选择器内的预设网格。
     *
     * @param {HTMLElement|null} pickerEl 图标选择器容器
     * @param {string} groupName          目标分组名，ALL 表示显示全部
     */
    function filterIconPickerGroup(pickerEl, groupName) {
        if (!pickerEl) {
            return;
        }
        var target = groupName || 'ALL';
        var tabs = pickerEl.querySelectorAll('[data-icon-group-tab]');
        tabs.forEach(function (tab) {
            tab.classList.toggle('is-active', readAttr(tab, 'data-icon-group-tab') === target);
        });
        var options = pickerEl.querySelectorAll('.icon-option');
        options.forEach(function (option) {
            var group = readAttr(option, 'data-icon-group');
            option.hidden = (target !== 'ALL' && group !== target);
        });
    }

    /**
     * 根据商品弹框「发货设置」中当前选择的出卡顺序，实时同步顶部「发货设置」Tab 徽标文案。
     */
    function syncProductDispatchBadge() {
        var select = document.getElementById('prodFieldCardDispatchMode');
        var badge = document.getElementById('prodDeliveryStatusBadge');
        if (!select || !badge) {
            return;
        }
        var selectedOpt = select.options && select.selectedIndex >= 0 ? select.options[select.selectedIndex] : null;
        var label = selectedOpt ? (readAttr(selectedOpt, 'data-label') || selectedOpt.textContent) : '旧卡先发';
        badge.textContent = label;
    }

    /**
     * 打开分类新增/编辑弹框并回填字段。
     */
    function handleCategoryModalTrigger(trigger) {
        var modal = document.getElementById('categoryModal');
        if (!modal) {
            return;
        }
        var mode = readAttr(trigger, 'data-mode') || 'create';
        var id = readAttr(trigger, 'data-id');

        var titleEl = document.getElementById('categoryModalTitle');
        var submitBtn = document.getElementById('categorySubmitBtn');
        var idInput = document.getElementById('catFieldId');
        var nameInput = document.getElementById('catFieldName');
        var iconInput = document.getElementById('catFieldIcon');
        var iconPicker = document.getElementById('categoryIconPicker');
        var descInput = document.getElementById('catFieldDescription');
        var sortInput = document.getElementById('catFieldSortOrder');
        var enabledInput = document.getElementById('catFieldEnabled');

        if (mode === 'edit' && id) {
            titleEl.textContent = '编辑分类 #' + id;
            submitBtn.textContent = '保存修改';
            idInput.value = id;
            nameInput.value = readAttr(trigger, 'data-name');
            var editCatIcon = readAttr(trigger, 'data-icon');
            if (iconInput) {
                iconInput.value = editCatIcon;
            }
            descInput.value = readAttr(trigger, 'data-description');
            sortInput.value = readAttr(trigger, 'data-sort-order') || '0';
            enabledInput.checked = readAttr(trigger, 'data-enabled') === 'true';
            filterIconPickerGroup(iconPicker, 'ALL');
            syncIconPicker(iconPicker, editCatIcon);
        } else {
            titleEl.textContent = '新增分类';
            submitBtn.textContent = '保存分类';
            idInput.value = '';
            nameInput.value = '';
            if (iconInput) {
                iconInput.value = '';
            }
            descInput.value = '';
            sortInput.value = '0';
            enabledInput.checked = true;
            filterIconPickerGroup(iconPicker, 'ALL');
            syncIconPicker(iconPicker, '');
        }

        openModal(modal);
    }

    /**
     * 标准商品详情 Typora 模板文案（供管理员在商品「商品详情」Tab 一键初始化结构化介绍）。
     */
    var DEFAULT_PRODUCT_TYPORA_TEMPLATE = [
        '## ✨ 商品核心权益',
        '- **正品独享保障**：独立凭据发货，稳定流畅不挤线',
        '- **全天候即时交付**：付款核验通过后自动解锁卡密，支持随时复制提取',
        '- ==质保期内异常免费换新==，售后响应快速透明',
        '',
        '## 📊 规格与交付说明',
        '| 项目 | 详细说明 |',
        '| :--- | :--- |',
        '| 交付形式 | 订单详情页 & 个人中心自动展示卡密 |',
        '| 适用设备 | 全平台通用（Web / iOS / Android / 桌面端） |',
        '| 质保政策 | 质保期内非人为违规导致失效包换 |',
        '',
        '## 🚀 使用步骤与核对清单',
        '- [x] 完成付款并在订单页提取账号/兑换码',
        '- [ ] 按卡密附带说明登录或完成激活绑定',
        '- [ ] 妥善保管订单凭据，避免外泄共享',
        '',
        '> [!IMPORTANT]',
        '> 数字卡密商品具有可复制性，一经发货不支持无理由退换；如遇登录或激活问题，请凭订单号提交工单联系客服处理。'
    ].join('\n');

    /**
     * 标准商城公告 Markdown 模板文案（供管理员在公告「公告正文」Tab 一键初始化上新/闪购动态）。
     */
    var DEFAULT_ANNOUNCEMENT_MARKDOWN_TEMPLATE = [
        '## 🔥 动态核心亮点',
        '- **热门会员大批补货**：库存充足，支持钱包余额与多链即时结算',
        '- ==限时特惠福利同步开启==，自动发卡商品付款即刻提取',
        '',
        '## 📋 本期上新与调价清单',
        '| 商品名称 | 规格说明 | 当前状态 |',
        '| :--- | :--- | :---: |',
        '| ChatGPT Plus 独享卡 | 1 个月 · 全额质保 | 现货秒发 |',
        '| Claude Pro 会员号 | 独立账号 · 稳定直连 | 已补货 |',
        '',
        '> [!TIP]',
        '> 登录商城「个人中心 · 我的订单」可随时回查历史卡密；如有疑问请提交工单或联系在线客服。'
    ].join('\n');

    /**
     * 刷新指定 Markdown / Typora 工作台容器内的实时解析预览、字数统计与关联 Tab 徽标。
     *
     * @param {HTMLElement|null} workbenchEl .typora-workbench 容器元素
     */
    function refreshWorkbenchPreview(workbenchEl) {
        if (!workbenchEl) {
            return;
        }
        var textarea = workbenchEl.querySelector('.typora-textarea');
        var previewEl = workbenchEl.querySelector('.typora-preview-body');
        var statsEl = workbenchEl.querySelector('[data-md-stats]') || document.getElementById('typoraStatsText');
        var kind = readAttr(workbenchEl, 'data-workbench-kind') || 'product';
        var badgeId = readAttr(workbenchEl, 'data-badge-id')
            || (kind === 'announcement' ? 'annDetailStatusBadge' : 'prodDetailStatusBadge');
        var emptyBadgeText = readAttr(workbenchEl, 'data-empty-badge-text')
            || (kind === 'announcement' ? 'Markdown 必填' : 'Typora 格式');
        var badgeEl = badgeId ? document.getElementById(badgeId) : null;

        if (!textarea || !previewEl) {
            return;
        }
        var raw = textarea.value || '';
        var hasContent = raw.trim().length > 0;

        if (badgeEl) {
            badgeEl.textContent = hasContent ? '已填写' : emptyBadgeText;
            badgeEl.className = hasContent ? 'tab-badge-filled' : 'tab-badge-muted';
        }

        if (window.TyporaMarkdown) {
            var stats = window.TyporaMarkdown.countStats(raw);
            if (statsEl) {
                statsEl.textContent = stats.chars + ' 字 · ' + stats.lines + ' 行';
            }
            if (hasContent) {
                previewEl.innerHTML = window.TyporaMarkdown.render(raw, { classPrefix: 'md' });
            } else if (kind === 'announcement') {
                previewEl.innerHTML =
                    '<div class="typora-empty-preview">' +
                        '<div class="typora-empty-title">公告 Markdown 实时预览区</div>' +
                        '<p>在左侧编写或粘贴 Markdown 格式公告正文，此处将实时渲染标题、价格表格、重点高亮与提示框效果。</p>' +
                        '<p class="muted">保存后将在前台「公告动态」页、首页置顶购物提示弹窗及 Telegram 广播消息中同步生效。</p>' +
                    '</div>';
            } else {
                previewEl.innerHTML =
                    '<div class="typora-empty-preview">' +
                        '<div class="typora-empty-title">Typora 解析效果实时预览区</div>' +
                        '<p>在左侧输入或粘贴 Typora（Markdown）文本，此处将实时渲染标题、表格、任务清单、代码块与 ==高亮== 效果。</p>' +
                        '<p class="muted">若留空不填，前台商城商品详情页将展示默认购买与提卡引导文案。</p>' +
                    '</div>';
            }
        } else {
            previewEl.textContent = raw;
        }
    }

    /**
     * 切换指定 Markdown 工作台的视图模式（split 分栏预览 / edit 仅编辑 / preview 仅预览）。
     */
    function setWorkbenchViewMode(workbenchEl, mode) {
        if (!workbenchEl || !mode) {
            return;
        }
        workbenchEl.setAttribute('data-editor-mode', mode);
        var modeBtns = workbenchEl.querySelectorAll('[data-md-view]');
        modeBtns.forEach(function (btn) {
            btn.classList.toggle('is-active', readAttr(btn, 'data-md-view') === mode);
        });
        refreshWorkbenchPreview(workbenchEl);
    }

    /**
     * 在指定工作台的 Markdown 文本框当前光标或选区处包裹/插入指定语法片段，并刷新实时预览。
     */
    function applyWorkbenchToolbarAction(workbenchEl, action) {
        if (!workbenchEl || !action) {
            return;
        }
        var textarea = workbenchEl.querySelector('.typora-textarea');
        if (!textarea) {
            return;
        }
        // 若当前处于纯预览视图，点击工具栏自动切回分栏预览以便编辑
        if (readAttr(workbenchEl, 'data-editor-mode') === 'preview') {
            setWorkbenchViewMode(workbenchEl, 'split');
        }

        var kind = readAttr(workbenchEl, 'data-workbench-kind') || 'product';
        var templateText = kind === 'announcement'
            ? DEFAULT_ANNOUNCEMENT_MARKDOWN_TEMPLATE
            : DEFAULT_PRODUCT_TYPORA_TEMPLATE;

        var start = textarea.selectionStart || 0;
        var end = textarea.selectionEnd || 0;
        var val = textarea.value || '';
        var selected = val.substring(start, end);
        var needLeadingNewline = start > 0 && val.charAt(start - 1) !== '\n';
        var lineLead = needLeadingNewline ? '\n' : '';

        if (action === 'template') {
            if (!val.trim()) {
                textarea.value = templateText;
            } else {
                textarea.value = val.replace(/\s*$/, '\n\n') + templateText;
            }
            textarea.focus();
            refreshWorkbenchPreview(workbenchEl);
            return;
        }

        var prefix = '';
        var suffix = '';
        var fallback = '';

        switch (action) {
            case 'h2':
                prefix = lineLead + '## ';
                fallback = '小节标题';
                break;
            case 'h3':
                prefix = lineLead + '### ';
                fallback = '子标题';
                break;
            case 'bold':
                prefix = '**';
                suffix = '**';
                fallback = '重点粗体';
                break;
            case 'italic':
                prefix = '*';
                suffix = '*';
                fallback = '斜体说明';
                break;
            case 'highlight':
                prefix = '==';
                suffix = '==';
                fallback = '高亮重点';
                break;
            case 'strike':
                prefix = '~~';
                suffix = '~~';
                fallback = '划线内容';
                break;
            case 'code':
                prefix = '`';
                suffix = '`';
                fallback = '代码或关键词';
                break;
            case 'ul':
                prefix = lineLead + '- ';
                fallback = '列表要点说明';
                break;
            case 'task':
                prefix = lineLead + '- [x] ';
                fallback = '已完成/支持项';
                break;
            case 'callout':
                prefix = lineLead + '> [!TIP]\n> ';
                fallback = '在此填写温馨提示或重要注意事项';
                break;
            case 'table':
                prefix = lineLead + '| 项目 | 详细说明 |\n| :--- | :--- |\n| ';
                suffix = ' | 内容详情 |\n';
                fallback = '名称或规格';
                break;
            case 'codeblock':
                prefix = lineLead + '```text\n';
                suffix = '\n```\n';
                fallback = '示例内容或说明';
                break;
            case 'link':
                prefix = '[';
                suffix = '](https://example.com)';
                fallback = '链接说明文字';
                break;
            case 'hr':
                prefix = lineLead + '\n---\n';
                fallback = '';
                break;
            default:
                return;
        }

        var body = selected || fallback;
        var inserted = prefix + body + suffix;
        textarea.value = val.substring(0, start) + inserted + val.substring(end);
        textarea.focus();
        var selStart = start + prefix.length;
        var selEnd = selStart + body.length;
        textarea.setSelectionRange(selStart, selEnd);
        refreshWorkbenchPreview(workbenchEl);
    }

    /**
     * 打开商品新增/编辑弹框并回填基础字段、「发货设置」配置与 Typora 商品详情预览。
     *
     * @param {HTMLElement} trigger      触发按钮
     * @param {string} [overrideTabName] 可选强制打开的目标 Tab（basic / delivery / detail）
     */
    function handleProductModalTrigger(trigger, overrideTabName) {
        var modal = document.getElementById('productModal');
        if (!modal) {
            return;
        }
        var mode = readAttr(trigger, 'data-mode') || 'create';
        var id = readAttr(trigger, 'data-id');
        var initialTab = overrideTabName || readAttr(trigger, 'data-initial-tab') || 'basic';

        var titleEl = document.getElementById('productModalTitle');
        var submitBtn = document.getElementById('productSubmitBtn');
        var productIconPicker = document.getElementById('productIconPicker');
        var productForm = document.getElementById('productModalForm');
        var shortNameEl = document.getElementById('prodFieldShortName');
        var deliveryTypeEl = document.getElementById('prodFieldDeliveryType');
        var dispatchModeEl = document.getElementById('prodFieldCardDispatchMode');
        var deliveryMsgEl = document.getElementById('prodFieldDeliveryMessage');
        var editStockBar = document.getElementById('prodCardPoolEditBar');
        var createStockHint = document.getElementById('prodCardPoolCreateHint');
        var stockNumEl = document.getElementById('prodModalStockNum');
        var manageCardsBtn = document.getElementById('prodModalManageCardsBtn');

        if (mode === 'edit' && id) {
            titleEl.textContent = '编辑商品 #' + id;
            submitBtn.textContent = '保存修改';
            document.getElementById('prodFieldId').value = id;
            document.getElementById('prodFieldCategoryId').value = readAttr(trigger, 'data-category-id');
            document.getElementById('prodFieldName').value = readAttr(trigger, 'data-name');
            if (shortNameEl) {
                shortNameEl.value = readAttr(trigger, 'data-short-name');
            }
            var editIcon = readAttr(trigger, 'data-icon');
            document.getElementById('prodFieldIcon').value = editIcon;
            document.getElementById('prodFieldPrice').value = readAttr(trigger, 'data-price');
            if (deliveryTypeEl) {
                deliveryTypeEl.value = 'AUTO_CARD';
            }
            document.getElementById('prodFieldForm').value = readAttr(trigger, 'data-product-form');
            if (dispatchModeEl) {
                dispatchModeEl.value = readAttr(trigger, 'data-card-dispatch-mode') || 'FIFO';
            }
            if (deliveryMsgEl) {
                deliveryMsgEl.value = readAttr(trigger, 'data-delivery-message');
            }
            document.getElementById('prodFieldDuration').value = readAttr(trigger, 'data-duration');
            document.getElementById('prodFieldWarranty').value = readAttr(trigger, 'data-warranty');
            document.getElementById('prodFieldSortOrder').value = readAttr(trigger, 'data-sort-order') || '0';
            document.getElementById('prodFieldMinQuantity').value = readAttr(trigger, 'data-min-quantity') || '1';
            document.getElementById('prodFieldMaxQuantity').value = readAttr(trigger, 'data-max-quantity') || '20';
            document.getElementById('prodFieldDescription').value = readAttr(trigger, 'data-description');
            document.getElementById('prodFieldEnabled').checked = readAttr(trigger, 'data-enabled') === 'true';
            if (editStockBar) {
                editStockBar.hidden = false;
            }
            if (createStockHint) {
                createStockHint.hidden = true;
            }
            if (stockNumEl) {
                stockNumEl.textContent = readAttr(trigger, 'data-available-stock') || '0';
            }
            if (manageCardsBtn) {
                manageCardsBtn.setAttribute('href', '/admin/cards?productId=' + encodeURIComponent(id));
            }
            filterIconPickerGroup(productIconPicker, 'ALL');
            syncIconPicker(productIconPicker, editIcon);
        } else {
            titleEl.textContent = '新增商品';
            submitBtn.textContent = '保存商品';
            document.getElementById('prodFieldId').value = '';
            // 若当前页已按分类筛选，新增商品默认选中该分类，减少重复选择
            var selectedCat = readAttr(trigger, 'data-default-category-id');
            document.getElementById('prodFieldCategoryId').value = selectedCat || '';
            document.getElementById('prodFieldName').value = '';
            if (shortNameEl) {
                shortNameEl.value = '';
            }
            document.getElementById('prodFieldIcon').value = '';
            document.getElementById('prodFieldPrice').value = '';
            if (deliveryTypeEl) {
                deliveryTypeEl.value = 'AUTO_CARD';
            }
            document.getElementById('prodFieldForm').value = '';
            if (dispatchModeEl) {
                dispatchModeEl.value = 'FIFO';
            }
            if (deliveryMsgEl) {
                deliveryMsgEl.value = '';
            }
            document.getElementById('prodFieldDuration').value = '';
            document.getElementById('prodFieldWarranty').value = '';
            document.getElementById('prodFieldSortOrder').value = '0';
            document.getElementById('prodFieldMinQuantity').value = '1';
            document.getElementById('prodFieldMaxQuantity').value = '20';
            document.getElementById('prodFieldDescription').value = '';
            document.getElementById('prodFieldEnabled').checked = true;
            if (editStockBar) {
                editStockBar.hidden = true;
            }
            if (createStockHint) {
                createStockHint.hidden = false;
            }
            filterIconPickerGroup(productIconPicker, 'ALL');
            syncIconPicker(productIconPicker, '');
        }

        if (productForm) {
            activateTab(productForm, initialTab, false);
        }
        var prodWorkbench = document.getElementById('typoraWorkbench');
        setWorkbenchViewMode(prodWorkbench, 'split');
        syncProductDispatchBadge();
        refreshWorkbenchPreview(prodWorkbench);
        openModal(modal);
    }

    /**
     * 打开公告新建/编辑弹框并回填类型、标题与 Markdown 正文预览。
     *
     * @param {HTMLElement} trigger      触发按钮
     * @param {string} [overrideTabName] 可选强制打开的目标 Tab（basic / detail）
     */
    function handleAnnouncementModalTrigger(trigger, overrideTabName) {
        var modal = document.getElementById('announcementModal');
        if (!modal) {
            return;
        }
        var mode = readAttr(trigger, 'data-mode') || 'create';
        var id = readAttr(trigger, 'data-id');
        var initialTab = overrideTabName || readAttr(trigger, 'data-initial-tab') || 'basic';

        var titleEl = document.getElementById('announcementModalTitle');
        var submitBtn = document.getElementById('announcementSubmitBtn');
        var annForm = document.getElementById('announcementModalForm');
        var annWorkbench = document.getElementById('annTyporaWorkbench');

        if (mode === 'edit' && id) {
            titleEl.textContent = '编辑公告 #' + id;
            submitBtn.textContent = '保存修改';
            document.getElementById('annFieldId').value = id;
            document.getElementById('annFieldType').value = readAttr(trigger, 'data-type') || 'GENERAL';
            document.getElementById('annFieldTitle').value = readAttr(trigger, 'data-title');
            document.getElementById('annFieldContent').value = readAttr(trigger, 'data-content');
        } else {
            titleEl.textContent = '新建公告';
            submitBtn.textContent = '保存公告';
            document.getElementById('annFieldId').value = '';
            document.getElementById('annFieldType').value = 'GENERAL';
            document.getElementById('annFieldTitle').value = '';
            document.getElementById('annFieldContent').value = '';
        }

        if (annForm) {
            activateTab(annForm, initialTab, false);
        }
        setWorkbenchViewMode(annWorkbench, 'split');
        refreshWorkbenchPreview(annWorkbench);
        openModal(modal);
    }

    /**
     * 打开通用 JSON 备份数据导入弹框并重置文件选择框与预检状态。
     */
    function handleImportModalTrigger() {
        var modal = document.getElementById('importDataModal');
        if (!modal) {
            return;
        }
        var fileInput = document.getElementById('importBackupFileInput');
        var precheckBox = document.getElementById('importFilePrecheckBox');
        var submitBtn = document.getElementById('importDataSubmitBtn');
        if (fileInput) {
            fileInput.value = '';
        }
        if (precheckBox) {
            precheckBox.hidden = true;
            precheckBox.textContent = '';
            precheckBox.className = 'import-precheck-box';
        }
        if (submitBtn) {
            submitBtn.disabled = false;
        }
        openModal(modal);
    }

    /**
     * 打开统一二次确认弹框，并绑定待提交的 POST 目标地址与按钮文案样式。
     */
    function handleConfirmTrigger(trigger) {
        var modal = document.getElementById('confirmModal');
        var form = document.getElementById('confirmModalForm');
        var titleEl = document.getElementById('confirmModalTitle');
        var messageEl = document.getElementById('confirmModalMessage');
        var submitBtn = document.getElementById('confirmModalSubmitBtn');
        if (!modal || !form || !titleEl || !messageEl || !submitBtn) {
            return;
        }

        var actionUrl = readAttr(trigger, 'data-confirm-action');
        if (!actionUrl) {
            return;
        }
        var title = readAttr(trigger, 'data-confirm-title') || '确认操作';
        var message = readAttr(trigger, 'data-confirm-message') || '确认执行该操作吗？';
        var btnText = readAttr(trigger, 'data-confirm-btn-text') || '确认';
        var btnClass = readAttr(trigger, 'data-confirm-btn-class') || 'btn-danger';

        form.setAttribute('action', actionUrl);
        titleEl.textContent = title;
        messageEl.textContent = message;
        submitBtn.textContent = btnText;
        submitBtn.className = 'btn ' + btnClass;

        openModal(modal);
    }

    /**
     * 统计添加卡密弹框中当前输入的非空有效行数并刷新计数角标。
     */
    function refreshCardImportLineCount() {
        var rawInput = document.getElementById('cardImportRawCards');
        var badge = document.getElementById('cardImportLineStats');
        if (!rawInput || !badge) {
            return;
        }
        var lines = (rawInput.value || '').split(/\r?\n/);
        var validCount = 0;
        for (var i = 0; i < lines.length; i++) {
            if (lines[i].trim().length > 0) {
                validCount++;
            }
        }
        badge.textContent = '待导入 ' + validCount + ' 条';
    }

    /**
     * 打开「添加卡密（批量导入）」弹框并初始化默认所属商品与去重状态。
     */
    function handleCardImportModalTrigger(trigger) {
        var modal = document.getElementById('cardImportModal');
        if (!modal) {
            return;
        }
        var defaultProductId = readAttr(trigger, 'data-default-product-id');
        var productSelect = document.getElementById('cardImportProductId');
        var noteInput = document.getElementById('cardImportNote');
        var rawTextarea = document.getElementById('cardImportRawCards');
        var dedupCheckbox = document.getElementById('cardImportDeduplicate');

        if (productSelect && defaultProductId) {
            productSelect.value = defaultProductId;
        }
        if (noteInput) {
            noteInput.value = '';
        }
        if (rawTextarea) {
            rawTextarea.value = '';
        }
        if (dedupCheckbox) {
            dedupCheckbox.checked = true;
        }
        refreshCardImportLineCount();
        openModal(modal);
    }

    /**
     * 打开「编辑单条卡密」弹框并回填原所属商品、卡密内容与备注说明。
     */
    function handleCardEditModalTrigger(trigger) {
        var modal = document.getElementById('cardEditModal');
        if (!modal) {
            return;
        }
        var id = readAttr(trigger, 'data-id');
        if (!id) {
            return;
        }
        var titleEl = document.getElementById('cardEditModalTitle');
        if (titleEl) {
            titleEl.textContent = '编辑卡密 #' + id;
        }
        document.getElementById('cardEditId').value = id;
        document.getElementById('cardEditProductId').value = readAttr(trigger, 'data-product-id');
        document.getElementById('cardEditContent').value = readAttr(trigger, 'data-card-content');
        document.getElementById('cardEditNote').value = readAttr(trigger, 'data-note');
        openModal(modal);
    }

    /**
     * 打开「导出卡密」弹框并同步当前页面的筛选默认值。
     */
    function handleCardExportModalTrigger(trigger) {
        var modal = document.getElementById('cardExportModal');
        if (!modal) {
            return;
        }
        var prodSelect = document.getElementById('cardExportProductId');
        var statusSelect = document.getElementById('cardExportStatus');
        var noteInput = document.getElementById('cardExportNote');
        var postActionSelect = document.getElementById('cardExportPostAction');

        if (prodSelect) {
            prodSelect.value = readAttr(trigger, 'data-default-product-id') || '';
        }
        if (statusSelect) {
            statusSelect.value = readAttr(trigger, 'data-default-status') || 'AVAILABLE';
        }
        if (noteInput) {
            noteInput.value = readAttr(trigger, 'data-default-note') || '';
        }
        if (postActionSelect) {
            postActionSelect.value = 'NONE';
        }
        openModal(modal);
    }

    /**
     * 同步卡密表格的全选框与已勾选数量提示角标。
     */
    function syncCardSelectionState() {
        var rowCheckboxes = document.querySelectorAll('.card-row-checkbox');
        var selectAll = document.getElementById('cardSelectAll');
        var badge = document.getElementById('cardSelectedBadge');
        var emptyHint = document.getElementById('cardBatchEmptyHint');

        var total = rowCheckboxes.length;
        var checkedCount = 0;
        rowCheckboxes.forEach(function (cb) {
            if (cb.checked) {
                checkedCount++;
            }
        });

        if (selectAll) {
            selectAll.checked = total > 0 && checkedCount === total;
            selectAll.indeterminate = checkedCount > 0 && checkedCount < total;
        }
        if (badge) {
            badge.hidden = checkedCount === 0;
            badge.textContent = '已选 ' + checkedCount + ' 条';
        }
        if (emptyHint && checkedCount > 0) {
            emptyHint.hidden = true;
        }
    }

    /**
     * 处理卡密管理页「锁定选中 / 解锁选中 / 删除选中」批量操作触发。
     */
    function handleCardBatchTrigger(trigger) {
        var action = readAttr(trigger, 'data-card-batch-trigger');
        var checkedBoxes = document.querySelectorAll('.card-row-checkbox:checked');
        var emptyHint = document.getElementById('cardBatchEmptyHint');
        if (!action) {
            return;
        }
        if (checkedBoxes.length === 0) {
            if (emptyHint) {
                emptyHint.hidden = false;
            }
            return;
        }
        if (emptyHint) {
            emptyHint.hidden = true;
        }

        var modal = document.getElementById('cardBatchModal');
        var titleEl = document.getElementById('cardBatchModalTitle');
        var msgEl = document.getElementById('cardBatchModalMessage');
        var actionInput = document.getElementById('cardBatchActionInput');
        var idsContainer = document.getElementById('cardBatchDynamicIds');
        var submitBtn = document.getElementById('cardBatchSubmitBtn');
        if (!modal || !titleEl || !msgEl || !actionInput || !idsContainer || !submitBtn) {
            return;
        }

        idsContainer.innerHTML = '';
        checkedBoxes.forEach(function (cb) {
            var hidden = document.createElement('input');
            hidden.type = 'hidden';
            hidden.name = 'cardIds';
            hidden.value = cb.value;
            idsContainer.appendChild(hidden);
        });
        actionInput.value = action;

        var count = checkedBoxes.length;
        if (action === 'LOCK') {
            titleEl.textContent = '批量锁定卡密';
            msgEl.textContent = '确认将已勾选的 ' + count + ' 条卡密中的「可用」卡密置为已锁定状态吗？锁定后暂停对外出售。';
            submitBtn.textContent = '确认锁定';
            submitBtn.className = 'btn btn-warning';
        } else if (action === 'UNLOCK') {
            titleEl.textContent = '批量解锁卡密';
            msgEl.textContent = '确认将已勾选的 ' + count + ' 条卡密中的「已锁定」卡密恢复为可用状态吗？';
            submitBtn.textContent = '确认解锁';
            submitBtn.className = 'btn btn-success';
        } else {
            titleEl.textContent = '批量删除卡密';
            msgEl.textContent = '确认永久删除已勾选的 ' + count + ' 条未售卡密记录吗？删除后不可恢复（已预占与已售出记录将被自动保护跳过）。';
            submitBtn.textContent = '确认删除';
            submitBtn.className = 'btn btn-danger';
        }

        openModal(modal);
    }

    document.addEventListener('DOMContentLoaded', function () {
        // 全局点击事件委托，统一响应弹框打开、关闭与确认操作
        document.addEventListener('click', function (event) {
            var closeTrigger = event.target.closest('[data-modal-close]');
            if (closeTrigger) {
                closeModal(closeTrigger.closest('.modal-backdrop'));
                return;
            }

            if (event.target.classList && event.target.classList.contains('modal-backdrop')) {
                closeModal(event.target);
                return;
            }

            var categoryTrigger = event.target.closest('[data-category-modal-trigger]');
            if (categoryTrigger) {
                event.preventDefault();
                handleCategoryModalTrigger(categoryTrigger);
                return;
            }

            var productTrigger = event.target.closest('[data-product-modal-trigger]');
            if (productTrigger) {
                event.preventDefault();
                handleProductModalTrigger(productTrigger);
                return;
            }

            // 商品列表行「发货设置」快捷按钮：复用同行编辑数据源并直接定位至「发货设置」Tab
            var productDeliveryShortcut = event.target.closest('[data-product-delivery-shortcut]');
            if (productDeliveryShortcut) {
                event.preventDefault();
                var delivRow = productDeliveryShortcut.closest('tr');
                var delivEditTrigger = delivRow ? delivRow.querySelector('[data-product-modal-trigger][data-mode="edit"]') : null;
                if (delivEditTrigger) {
                    handleProductModalTrigger(delivEditTrigger, 'delivery');
                }
                return;
            }

            // 商品列表行「商品详情」快捷按钮：复用同行编辑数据源并直接定位至「商品详情」Tab
            var productDetailShortcut = event.target.closest('[data-product-detail-shortcut]');
            if (productDetailShortcut) {
                event.preventDefault();
                var row = productDetailShortcut.closest('tr');
                var rowEditTrigger = row ? row.querySelector('[data-product-modal-trigger][data-mode="edit"]') : null;
                if (rowEditTrigger) {
                    handleProductModalTrigger(rowEditTrigger, 'detail');
                }
                return;
            }

            // 卡密管理页：添加卡密 / 编辑卡密 / 导出卡密 / 批量动作
            var cardImportTrigger = event.target.closest('[data-card-import-modal-trigger]');
            if (cardImportTrigger) {
                event.preventDefault();
                handleCardImportModalTrigger(cardImportTrigger);
                return;
            }

            var cardEditTrigger = event.target.closest('[data-card-edit-modal-trigger]');
            if (cardEditTrigger) {
                event.preventDefault();
                handleCardEditModalTrigger(cardEditTrigger);
                return;
            }

            var cardExportTrigger = event.target.closest('[data-card-export-modal-trigger]');
            if (cardExportTrigger) {
                event.preventDefault();
                handleCardExportModalTrigger(cardExportTrigger);
                return;
            }

            var cardBatchTrigger = event.target.closest('[data-card-batch-trigger]');
            if (cardBatchTrigger) {
                event.preventDefault();
                handleCardBatchTrigger(cardBatchTrigger);
                return;
            }

            // 通用 Markdown / Typora 快捷工具栏按钮（兼容商品详情与公告正文工作台）
            var mdActionBtn = event.target.closest('[data-md-action]');
            if (mdActionBtn) {
                event.preventDefault();
                applyWorkbenchToolbarAction(mdActionBtn.closest('.typora-workbench'), readAttr(mdActionBtn, 'data-md-action'));
                return;
            }

            // 通用 Markdown / Typora 视图切换按钮（分栏预览 / 仅编辑 / 预览效果）
            var mdViewBtn = event.target.closest('[data-md-view]');
            if (mdViewBtn) {
                event.preventDefault();
                setWorkbenchViewMode(mdViewBtn.closest('.typora-workbench'), readAttr(mdViewBtn, 'data-md-view'));
                return;
            }

            var announcementTrigger = event.target.closest('[data-announcement-modal-trigger]');
            if (announcementTrigger) {
                event.preventDefault();
                handleAnnouncementModalTrigger(announcementTrigger);
                return;
            }

            // 公告列表行「公告正文」快捷按钮：复用同行编辑数据源并直接定位至「公告正文」Tab
            var announcementDetailShortcut = event.target.closest('[data-announcement-detail-shortcut]');
            if (announcementDetailShortcut) {
                event.preventDefault();
                var annRow = announcementDetailShortcut.closest('tr');
                var annEditTrigger = annRow ? annRow.querySelector('[data-announcement-modal-trigger][data-mode="edit"]') : null;
                if (annEditTrigger) {
                    handleAnnouncementModalTrigger(annEditTrigger, 'detail');
                }
                return;
            }

            var confirmTrigger = event.target.closest('[data-confirm-action]');
            if (confirmTrigger) {
                event.preventDefault();
                handleConfirmTrigger(confirmTrigger);
                return;
            }

            var importTrigger = event.target.closest('[data-import-modal-trigger]');
            if (importTrigger) {
                event.preventDefault();
                handleImportModalTrigger();
                return;
            }

            // 通用图标选择器：点击分组标签
            var iconGroupTab = event.target.closest('[data-icon-group-tab]');
            if (iconGroupTab) {
                event.preventDefault();
                var tabPicker = iconGroupTab.closest('[data-icon-picker]');
                filterIconPickerGroup(tabPicker, readAttr(iconGroupTab, 'data-icon-group-tab'));
                return;
            }

            // 通用图标选择器：点击预设图标块
            var iconOption = event.target.closest('[data-icon-value]');
            if (iconOption) {
                event.preventDefault();
                var optionPicker = iconOption.closest('[data-icon-picker]');
                var iconInput = optionPicker ? optionPicker.querySelector('[data-icon-input]') : null;
                var chosen = readAttr(iconOption, 'data-icon-value');
                if (iconInput) {
                    iconInput.value = chosen;
                }
                syncIconPicker(optionPicker, chosen);
                return;
            }

            // 通用图标选择器：恢复默认图标
            var iconResetBtn = event.target.closest('[data-icon-reset]');
            if (iconResetBtn) {
                event.preventDefault();
                var resetPicker = iconResetBtn.closest('[data-icon-picker]');
                var resetInput = resetPicker ? resetPicker.querySelector('[data-icon-input]') : null;
                if (resetInput) {
                    resetInput.value = '';
                }
                syncIconPicker(resetPicker, '');
                return;
            }

            // 通用分 Tab 切换（支持设置页主 Tab、支付子 Tab、商品弹框双 Tab 与公告弹框双 Tab 独立切换）
            var tabTrigger = event.target.closest('[data-tab-target]');
            if (tabTrigger) {
                event.preventDefault();
                var tabGroup = tabTrigger.closest('[data-tab-group]');
                var nextTab = readAttr(tabTrigger, 'data-tab-target');
                activateTab(tabGroup, nextTab, true);
                if (tabGroup && nextTab === 'detail') {
                    var innerWorkbench = tabGroup.querySelector('.typora-workbench');
                    if (innerWorkbench) {
                        refreshWorkbenchPreview(innerWorkbench);
                    }
                }
            }
        });

        // 初始化设置页主 Tab 的 URL Hash 恢复（仅在服务端未强制指定 Tab 时生效）
        var hashSyncGroups = document.querySelectorAll('[data-tab-group][data-tab-hash-sync="true"]');
        hashSyncGroups.forEach(function (groupEl) {
            if (readAttr(groupEl, 'data-tab-server-locked') === 'true') {
                return;
            }
            var prefix = '#tab-' + readAttr(groupEl, 'data-tab-group') + '-';
            if (window.location.hash && window.location.hash.indexOf(prefix) === 0) {
                var targetFromHash = window.location.hash.substring(prefix.length);
                activateTab(groupEl, targetFromHash, false);
            }
        });

        // 监听所有图标选择器手动输入自定义 Emoji，实时刷新预览与高亮
        var iconPickers = document.querySelectorAll('[data-icon-picker]');
        iconPickers.forEach(function (picker) {
            var input = picker.querySelector('[data-icon-input]');
            if (!input) {
                return;
            }
            input.addEventListener('input', function () {
                syncIconPicker(picker, input.value);
            });
            syncIconPicker(picker, input.value);
        });

        // ESC 键关闭当前最顶层的已打开弹框
        document.addEventListener('keydown', function (event) {
            if (event.key !== 'Escape') {
                return;
            }
            var openModals = document.querySelectorAll('.modal-backdrop:not([hidden])');
            if (openModals.length > 0) {
                closeModal(openModals[openModals.length - 1]);
            }
        });

        // 监听商品「发货设置」出卡顺序切换，实时同步顶部 Tab 徽标
        var dispatchModeSelect = document.getElementById('prodFieldCardDispatchMode');
        if (dispatchModeSelect) {
            dispatchModeSelect.addEventListener('change', syncProductDispatchBadge);
            syncProductDispatchBadge();
        }

        // 监听添加卡密弹框多行输入，实时更新有效卡密条数角标
        var cardImportRaw = document.getElementById('cardImportRawCards');
        if (cardImportRaw) {
            cardImportRaw.addEventListener('input', refreshCardImportLineCount);
        }

        // 监听卡密管理表格全选框与单行勾选框
        var cardSelectAll = document.getElementById('cardSelectAll');
        if (cardSelectAll) {
            cardSelectAll.addEventListener('change', function () {
                var rowBoxes = document.querySelectorAll('.card-row-checkbox');
                rowBoxes.forEach(function (cb) {
                    cb.checked = cardSelectAll.checked;
                });
                syncCardSelectionState();
            });
        }
        document.addEventListener('change', function (event) {
            if (event.target && event.target.classList && event.target.classList.contains('card-row-checkbox')) {
                syncCardSelectionState();
            }
        });
        syncCardSelectionState();

        // 导出卡密表单提交后自动收起弹框（下载文件流不会刷新当前页面）
        var cardExportForm = document.getElementById('cardExportForm');
        if (cardExportForm) {
            cardExportForm.addEventListener('submit', function () {
                window.setTimeout(function () {
                    closeModal(document.getElementById('cardExportModal'));
                }, 150);
            });
        }

        // 监听所有 Markdown / Typora 工作台输入框输入与快捷键（实时解析预览 + Tab 缩进 + Ctrl/Cmd+B/I）
        var workbenches = document.querySelectorAll('.typora-workbench');
        workbenches.forEach(function (wb) {
            var mdInput = wb.querySelector('.typora-textarea');
            if (!mdInput) {
                return;
            }
            mdInput.addEventListener('input', function () {
                refreshWorkbenchPreview(wb);
            });
            mdInput.addEventListener('keydown', function (e) {
                if (e.key === 'Tab') {
                    e.preventDefault();
                    var s = mdInput.selectionStart || 0;
                    var endPos = mdInput.selectionEnd || 0;
                    var v = mdInput.value || '';
                    mdInput.value = v.substring(0, s) + '  ' + v.substring(endPos);
                    mdInput.setSelectionRange(s + 2, s + 2);
                    refreshWorkbenchPreview(wb);
                } else if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'b') {
                    e.preventDefault();
                    applyWorkbenchToolbarAction(wb, 'bold');
                } else if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'i') {
                    e.preventDefault();
                    applyWorkbenchToolbarAction(wb, 'italic');
                }
            });
            refreshWorkbenchPreview(wb);
        });

        // 跨 Tab 必填校验守护：支持商品弹框与公告弹框在任意 Tab 或纯预览视图下点击保存时，自动定位到首个未通过校验的字段所在面板
        var modalTabForms = document.querySelectorAll('form.modal-form[data-tab-group]');
        modalTabForms.forEach(function (tabForm) {
            var submitBtn = tabForm.querySelector('button[type="submit"]');
            if (!submitBtn) {
                return;
            }
            submitBtn.addEventListener('click', function () {
                var panels = tabForm.querySelectorAll('[data-tab-panel]');
                for (var p = 0; p < panels.length; p++) {
                    var panel = panels[p];
                    var controls = panel.querySelectorAll('input, select, textarea');
                    for (var idx = 0; idx < controls.length; idx++) {
                        if (typeof controls[idx].checkValidity === 'function' && !controls[idx].checkValidity()) {
                            activateTab(tabForm, readAttr(panel, 'data-tab-panel'), false);
                            var parentWb = controls[idx].closest('.typora-workbench');
                            if (parentWb && readAttr(parentWb, 'data-editor-mode') === 'preview') {
                                setWorkbenchViewMode(parentWb, 'split');
                            }
                            return;
                        }
                    }
                }
            });
        });

        // 兼容通过 ?editId=xxx 直链进入页面：自动弹出编辑弹框
        var autoOpenModals = document.querySelectorAll('.modal-backdrop[data-auto-open="true"]');
        autoOpenModals.forEach(function (modal) {
            openModal(modal);
        });

        // 备份导入文件本地即时预检（选择 JSON 文件后立即核验模块标识与条目数，防止选错备份文件）
        var importFileInput = document.getElementById('importBackupFileInput');
        var importForm = document.getElementById('importDataModalForm');
        var importPrecheckBox = document.getElementById('importFilePrecheckBox');
        var importSubmitBtn = document.getElementById('importDataSubmitBtn');
        if (importFileInput && importForm && importPrecheckBox) {
            importFileInput.addEventListener('change', function () {
                if (!importFileInput.files || !importFileInput.files[0]) {
                    importPrecheckBox.hidden = true;
                    if (importSubmitBtn) {
                        importSubmitBtn.disabled = false;
                    }
                    return;
                }
                var file = importFileInput.files[0];
                var expectedMod = readAttr(importForm, 'data-expected-module');
                var reader = new FileReader();
                reader.onload = function () {
                    try {
                        var parsed = JSON.parse(String(reader.result || ''));
                        var actualMod = parsed && parsed.module ? String(parsed.module) : '';
                        var itemCount = parsed && Array.isArray(parsed.items) ? parsed.items.length : -1;
                        if (!actualMod || itemCount < 0) {
                            importPrecheckBox.className = 'import-precheck-box is-error';
                            importPrecheckBox.textContent = '⚠️ 未识别到有效的系统备份结构（缺少 module 或 items 字段）';
                            importPrecheckBox.hidden = false;
                            if (importSubmitBtn) {
                                importSubmitBtn.disabled = true;
                            }
                            return;
                        }
                        if (expectedMod && actualMod.toLowerCase() !== expectedMod.toLowerCase()) {
                            importPrecheckBox.className = 'import-precheck-box is-error';
                            importPrecheckBox.textContent = '⚠️ 备份模块不匹配：当前页面需要 [' + expectedMod + ']，但所选文件为 [' + actualMod + ']';
                            importPrecheckBox.hidden = false;
                            if (importSubmitBtn) {
                                importSubmitBtn.disabled = true;
                            }
                            return;
                        }
                        importPrecheckBox.className = 'import-precheck-box is-ok';
                        importPrecheckBox.textContent = '✅ 备份校验通过：模块 [' + actualMod + '] · 共 ' + itemCount + ' 条记录'
                            + (parsed.exportedAt ? ' · 导出于 ' + parsed.exportedAt : '');
                        importPrecheckBox.hidden = false;
                        if (importSubmitBtn) {
                            importSubmitBtn.disabled = false;
                        }
                    } catch (err) {
                        importPrecheckBox.className = 'import-precheck-box is-error';
                        importPrecheckBox.textContent = '⚠️ 所选文件不是合法的 UTF-8 JSON 格式';
                        importPrecheckBox.hidden = false;
                        if (importSubmitBtn) {
                            importSubmitBtn.disabled = true;
                        }
                    }
                };
                reader.readAsText(file, 'UTF-8');
            });
        }

        // 售后客服二维码文件选择实时本地预览（无需等待提交即可核对图片是否选对）
        var qrFileInputs = document.querySelectorAll('[data-qr-file-input]');
        qrFileInputs.forEach(function (fileInput) {
            fileInput.addEventListener('change', function () {
                var channel = readAttr(fileInput, 'data-qr-file-input');
                var previewBox = document.querySelector('[data-qr-preview-box="' + channel + '"]');
                var previewImg = document.querySelector('[data-qr-preview-img="' + channel + '"]');
                var statusText = document.querySelector('[data-qr-status-text="' + channel + '"]');
                if (!previewBox || !previewImg) {
                    return;
                }
                if (fileInput.files && fileInput.files[0]) {
                    previewImg.src = URL.createObjectURL(fileInput.files[0]);
                    previewBox.hidden = false;
                    if (statusText) {
                        statusText.textContent = '已选择新图片（点击底部保存生效）';
                    }
                }
            });
        });
    });
})();
