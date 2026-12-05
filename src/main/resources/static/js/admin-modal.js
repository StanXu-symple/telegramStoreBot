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
     * 根据商品弹框中当前选择的发货方式，刷新人工库存字段提示文案。
     */
    function syncProductDeliveryHint() {
        var select = document.getElementById('prodFieldDeliveryType');
        var hint = document.getElementById('prodManualStockHint');
        if (!select || !hint) {
            return;
        }
        if (select.value === 'AUTO_CARD') {
            hint.textContent = '自动发货商品库存由「卡密池」实时统计，此处填 0 即可';
        } else if (select.value === 'SUPPLIER') {
            hint.textContent = '供应商代发商品与人工发货共用此处库存计数';
        } else {
            hint.textContent = '人工发货商品的可售库存数量，下单后自动扣减';
        }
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
     * 标准商品详情 Typora 模板文案（供管理员在「商品详情」Tab 一键初始化结构化介绍）。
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
     * 刷新商品弹框「商品详情」Tab 的 Typora 解析预览、字数统计及顶部徽标状态。
     */
    function refreshProductMarkdownPreview() {
        var textarea = document.getElementById('prodFieldDescription');
        var previewEl = document.getElementById('prodDetailPreview');
        var statsEl = document.getElementById('typoraStatsText');
        var badgeEl = document.getElementById('prodDetailStatusBadge');
        if (!textarea || !previewEl) {
            return;
        }
        var raw = textarea.value || '';
        var hasContent = raw.trim().length > 0;

        if (badgeEl) {
            badgeEl.textContent = hasContent ? '已填写' : 'Typora 格式';
            badgeEl.className = hasContent ? 'tab-badge-filled' : 'tab-badge-muted';
        }

        if (window.TyporaMarkdown) {
            var stats = window.TyporaMarkdown.countStats(raw);
            if (statsEl) {
                statsEl.textContent = stats.chars + ' 字 · ' + stats.lines + ' 行';
            }
            if (hasContent) {
                previewEl.innerHTML = window.TyporaMarkdown.render(raw, { classPrefix: 'md' });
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
     * 切换商品详情 Typora 工作台的视图模式（split 分栏预览 / edit 仅编辑 / preview 仅预览）。
     */
    function setTyporaEditorViewMode(mode) {
        var workbench = document.getElementById('typoraWorkbench');
        if (!workbench || !mode) {
            return;
        }
        workbench.setAttribute('data-editor-mode', mode);
        var modeBtns = workbench.querySelectorAll('[data-md-view]');
        modeBtns.forEach(function (btn) {
            btn.classList.toggle('is-active', readAttr(btn, 'data-md-view') === mode);
        });
        refreshProductMarkdownPreview();
    }

    /**
     * 在商品详情文本框当前光标或选区处包裹/插入指定 Typora 语法片段，并刷新实时预览。
     */
    function applyTyporaToolbarAction(action) {
        var textarea = document.getElementById('prodFieldDescription');
        if (!textarea || !action) {
            return;
        }
        // 若当前处于纯预览视图，点击工具栏自动切回分栏预览以便编辑
        var workbench = document.getElementById('typoraWorkbench');
        if (workbench && readAttr(workbench, 'data-editor-mode') === 'preview') {
            setTyporaEditorViewMode('split');
        }

        var start = textarea.selectionStart || 0;
        var end = textarea.selectionEnd || 0;
        var val = textarea.value || '';
        var selected = val.substring(start, end);
        var needLeadingNewline = start > 0 && val.charAt(start - 1) !== '\n';
        var lineLead = needLeadingNewline ? '\n' : '';

        if (action === 'template') {
            if (!val.trim()) {
                textarea.value = DEFAULT_PRODUCT_TYPORA_TEMPLATE;
            } else {
                textarea.value = val.replace(/\s*$/, '\n\n') + DEFAULT_PRODUCT_TYPORA_TEMPLATE;
            }
            textarea.focus();
            refreshProductMarkdownPreview();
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
                fallback = '兑换指令或格式';
                break;
            case 'ul':
                prefix = lineLead + '- ';
                fallback = '列表要点说明';
                break;
            case 'task':
                prefix = lineLead + '- [x] ';
                fallback = '支持权益项';
                break;
            case 'callout':
                prefix = lineLead + '> [!TIP]\n> ';
                fallback = '在此填写温馨提示或售后注意事项';
                break;
            case 'table':
                prefix = lineLead + '| 规格项目 | 参数说明 |\n| :--- | :--- |\n| ';
                suffix = ' | 详细参数 |\n';
                fallback = '账号类型';
                break;
            case 'codeblock':
                prefix = lineLead + '```text\n';
                suffix = '\n```\n';
                fallback = '示例格式或激活步骤';
                break;
            case 'link':
                prefix = '[';
                suffix = '](https://example.com)';
                fallback = '官方说明链接';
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
        refreshProductMarkdownPreview();
    }

    /**
     * 打开商品新增/编辑弹框并回填基础字段、扩展规格与 Typora 商品详情预览。
     *
     * @param {HTMLElement} trigger      触发按钮
     * @param {string} [overrideTabName] 可选强制打开的目标 Tab（basic / detail）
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

        if (mode === 'edit' && id) {
            titleEl.textContent = '编辑商品 #' + id;
            submitBtn.textContent = '保存修改';
            document.getElementById('prodFieldId').value = id;
            document.getElementById('prodFieldCategoryId').value = readAttr(trigger, 'data-category-id');
            document.getElementById('prodFieldName').value = readAttr(trigger, 'data-name');
            var editIcon = readAttr(trigger, 'data-icon');
            document.getElementById('prodFieldIcon').value = editIcon;
            document.getElementById('prodFieldPrice').value = readAttr(trigger, 'data-price');
            document.getElementById('prodFieldDeliveryType').value = readAttr(trigger, 'data-delivery-type') || 'AUTO_CARD';
            document.getElementById('prodFieldForm').value = readAttr(trigger, 'data-product-form');
            document.getElementById('prodFieldDuration').value = readAttr(trigger, 'data-duration');
            document.getElementById('prodFieldWarranty').value = readAttr(trigger, 'data-warranty');
            document.getElementById('prodFieldManualStock').value = readAttr(trigger, 'data-manual-stock') || '0';
            document.getElementById('prodFieldSortOrder').value = readAttr(trigger, 'data-sort-order') || '0';
            document.getElementById('prodFieldMinQuantity').value = readAttr(trigger, 'data-min-quantity') || '1';
            document.getElementById('prodFieldMaxQuantity').value = readAttr(trigger, 'data-max-quantity') || '20';
            document.getElementById('prodFieldDescription').value = readAttr(trigger, 'data-description');
            document.getElementById('prodFieldEnabled').checked = readAttr(trigger, 'data-enabled') === 'true';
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
            document.getElementById('prodFieldIcon').value = '';
            document.getElementById('prodFieldPrice').value = '';
            document.getElementById('prodFieldDeliveryType').value = 'AUTO_CARD';
            document.getElementById('prodFieldForm').value = '';
            document.getElementById('prodFieldDuration').value = '';
            document.getElementById('prodFieldWarranty').value = '';
            document.getElementById('prodFieldManualStock').value = '0';
            document.getElementById('prodFieldSortOrder').value = '0';
            document.getElementById('prodFieldMinQuantity').value = '1';
            document.getElementById('prodFieldMaxQuantity').value = '20';
            document.getElementById('prodFieldDescription').value = '';
            document.getElementById('prodFieldEnabled').checked = true;
            filterIconPickerGroup(productIconPicker, 'ALL');
            syncIconPicker(productIconPicker, '');
        }

        if (productForm) {
            activateTab(productForm, initialTab, false);
        }
        setTyporaEditorViewMode('split');
        syncProductDeliveryHint();
        refreshProductMarkdownPreview();
        openModal(modal);
    }

    /**
     * 打开公告新建/编辑弹框并回填类型、标题与正文。
     */
    function handleAnnouncementModalTrigger(trigger) {
        var modal = document.getElementById('announcementModal');
        if (!modal) {
            return;
        }
        var mode = readAttr(trigger, 'data-mode') || 'create';
        var id = readAttr(trigger, 'data-id');

        var titleEl = document.getElementById('announcementModalTitle');
        var submitBtn = document.getElementById('announcementSubmitBtn');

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

            // 商品详情 Typora 快捷工具栏按钮
            var mdActionBtn = event.target.closest('[data-md-action]');
            if (mdActionBtn) {
                event.preventDefault();
                applyTyporaToolbarAction(readAttr(mdActionBtn, 'data-md-action'));
                return;
            }

            // 商品详情 Typora 视图切换按钮（分栏预览 / 仅编辑 / 预览效果）
            var mdViewBtn = event.target.closest('[data-md-view]');
            if (mdViewBtn) {
                event.preventDefault();
                setTyporaEditorViewMode(readAttr(mdViewBtn, 'data-md-view'));
                return;
            }

            var announcementTrigger = event.target.closest('[data-announcement-modal-trigger]');
            if (announcementTrigger) {
                event.preventDefault();
                handleAnnouncementModalTrigger(announcementTrigger);
                return;
            }

            var confirmTrigger = event.target.closest('[data-confirm-action]');
            if (confirmTrigger) {
                event.preventDefault();
                handleConfirmTrigger(confirmTrigger);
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

            // 通用分 Tab 切换（支持设置页主 Tab、支付子 Tab 与商品弹框双 Tab 独立切换）
            var tabTrigger = event.target.closest('[data-tab-target]');
            if (tabTrigger) {
                event.preventDefault();
                var tabGroup = tabTrigger.closest('[data-tab-group]');
                var nextTab = readAttr(tabTrigger, 'data-tab-target');
                activateTab(tabGroup, nextTab, true);
                if (tabGroup && readAttr(tabGroup, 'data-tab-group') === 'productModal' && nextTab === 'detail') {
                    refreshProductMarkdownPreview();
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

        // 监听商品发货方式切换，实时更新人工库存字段说明
        var deliverySelect = document.getElementById('prodFieldDeliveryType');
        if (deliverySelect) {
            deliverySelect.addEventListener('change', syncProductDeliveryHint);
            syncProductDeliveryHint();
        }

        // 监听商品详情 Typora 文本框输入与快捷键（实时解析预览 + Tab 缩进 + Ctrl/Cmd+B/I）
        var prodDescInput = document.getElementById('prodFieldDescription');
        if (prodDescInput) {
            prodDescInput.addEventListener('input', refreshProductMarkdownPreview);
            prodDescInput.addEventListener('keydown', function (e) {
                if (e.key === 'Tab') {
                    e.preventDefault();
                    var s = prodDescInput.selectionStart || 0;
                    var endPos = prodDescInput.selectionEnd || 0;
                    var v = prodDescInput.value || '';
                    prodDescInput.value = v.substring(0, s) + '  ' + v.substring(endPos);
                    prodDescInput.setSelectionRange(s + 2, s + 2);
                    refreshProductMarkdownPreview();
                } else if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'b') {
                    e.preventDefault();
                    applyTyporaToolbarAction('bold');
                } else if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'i') {
                    e.preventDefault();
                    applyTyporaToolbarAction('italic');
                }
            });
            refreshProductMarkdownPreview();
        }

        // 跨 Tab 必填校验守护：当管理员停留在「商品详情」Tab 点击保存而「基本信息」有必填项未填时，自动切回「基本信息」展示校验提示
        var productSubmitBtn = document.getElementById('productSubmitBtn');
        var productModalForm = document.getElementById('productModalForm');
        if (productSubmitBtn && productModalForm) {
            productSubmitBtn.addEventListener('click', function () {
                var basicPanel = productModalForm.querySelector('[data-tab-panel="basic"]');
                if (!basicPanel || !basicPanel.hidden) {
                    return;
                }
                var controls = basicPanel.querySelectorAll('input, select, textarea');
                for (var idx = 0; idx < controls.length; idx++) {
                    if (typeof controls[idx].checkValidity === 'function' && !controls[idx].checkValidity()) {
                        activateTab(productModalForm, 'basic', false);
                        break;
                    }
                }
            });
        }

        // 兼容通过 ?editId=xxx 直链进入页面：自动弹出编辑弹框
        var autoOpenModals = document.querySelectorAll('.modal-backdrop[data-auto-open="true"]');
        autoOpenModals.forEach(function (modal) {
            openModal(modal);
        });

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
