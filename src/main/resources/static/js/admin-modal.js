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

        // 延迟一帧聚焦到弹框内第一个可编辑控件，提升键盘操作体验
        window.requestAnimationFrame(function () {
            var firstInput = modal.querySelector(
                'input:not([type="hidden"]):not([type="checkbox"]):not([disabled]), select:not([disabled]), textarea:not([disabled])'
            );
            if (firstInput) {
                firstInput.focus();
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
     * 打开商品新增/编辑弹框并回填基础字段及扩展规格（发货形态/时长/保修）。
     */
    function handleProductModalTrigger(trigger) {
        var modal = document.getElementById('productModal');
        if (!modal) {
            return;
        }
        var mode = readAttr(trigger, 'data-mode') || 'create';
        var id = readAttr(trigger, 'data-id');

        var titleEl = document.getElementById('productModalTitle');
        var submitBtn = document.getElementById('productSubmitBtn');
        var productIconPicker = document.getElementById('productIconPicker');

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

        syncProductDeliveryHint();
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

            // 通用分 Tab 切换（支持设置页主 Tab 与支付子 Tab 独立切换）
            var tabTrigger = event.target.closest('[data-tab-target]');
            if (tabTrigger) {
                event.preventDefault();
                var tabGroup = tabTrigger.closest('[data-tab-group]');
                activateTab(tabGroup, readAttr(tabTrigger, 'data-tab-target'), true);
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
