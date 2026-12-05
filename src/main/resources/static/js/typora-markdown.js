/**
 * 纯离线 Typora / GFM Markdown 安全解析与 HTML 渲染引擎（无任何外部依赖或 CDN）。
 * 支持语法：
 * 1. 多级标题（# ~ ######）与 [TOC] 自动目录生成；
 * 2. 粗体（** / __）、斜体（* / _）、粗斜体（***）、删除线（~~）、Typora 高亮（==文本==）、下划线（<u>）、按键（<kbd>）；
 * 3. 行内代码（`code`）与围栏代码块（```lang / ~~~lang）；
 * 4. 引用块（>）及 Typora / GitHub 风格提示框（> [!NOTE] / [!TIP] / [!IMPORTANT] / [!WARNING] / [!CAUTION]）；
 * 5. 无序列表、有序列表、嵌套缩进子列表与 Typora 任务清单（- [ ] / - [x]）；
 * 6. 管道符表格（支持左/中/右对齐与单元格内转义竖线 \|）；
 * 7. 安全协议白名单校验的超链接与图片（拦截 javascript: / data: / vbscript: 等危险协议，全量转义原始 HTML 防止 XSS）。
 */
(function (global) {
    'use strict';

    var CALLOUT_META = {
        NOTE: { cls: 'note', icon: 'ℹ️', title: '说明' },
        TIP: { cls: 'tip', icon: '💡', title: '实用提示' },
        IMPORTANT: { cls: 'important', icon: '📌', title: '重要须知' },
        WARNING: { cls: 'warning', icon: '⚠️', title: '注意事项' },
        CAUTION: { cls: 'caution', icon: '🚨', title: '必读提醒' }
    };

    /**
     * 对不可信文本执行完整 HTML 实体转义。
     */
    function escapeHtml(str) {
        if (!str) {
            return '';
        }
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    /**
     * 还原基础 HTML 实体以用于协议安全检查。
     */
    function decodeBasicEntities(str) {
        return String(str || '')
            .replace(/&amp;/g, '&')
            .replace(/&lt;/g, '<')
            .replace(/&gt;/g, '>')
            .replace(/&quot;/g, '"')
            .replace(/&#39;/g, "'");
    }

    /**
     * 严格校验并净化超链接或图片 URL，拒绝一切脚本或内联数据协议。
     *
     * @param {string} rawUrl   原始 URL
     * @param {boolean} isImage 是否为图片资源
     * @returns {string|null}   合法安全 URL（已做属性转义），非法返回 null
     */
    function sanitizeUrl(rawUrl, isImage) {
        if (!rawUrl) {
            return null;
        }
        var decoded = decodeBasicEntities(rawUrl).replace(/[\u0000-\u001F\u007F\s]+/g, '').trim();
        if (!decoded) {
            return null;
        }
        var lower = decoded.toLowerCase();
        if (lower.indexOf('https://') === 0 || lower.indexOf('http://') === 0) {
            return escapeHtml(decoded);
        }
        if (!isImage && lower.indexOf('mailto:') === 0) {
            return escapeHtml(decoded);
        }
        if (!isImage && decoded.charAt(0) === '#' && decoded.length > 1) {
            return escapeHtml(decoded);
        }
        // 允许站内相对静态路径，但禁止协议相对路径 // 与后台管理路径 /admin
        if (decoded.charAt(0) === '/' && decoded.charAt(1) !== '/' && lower.indexOf('/admin') !== 0) {
            return escapeHtml(decoded);
        }
        return null;
    }

    /**
     * 剥离文档首部可选的 YAML Front Matter（仅当首行为 --- 且包含键值冒号时剥离）。
     */
    function stripFrontMatter(src) {
        if (src.indexOf('---\n') !== 0) {
            return src;
        }
        var closeIdx = src.indexOf('\n---\n', 4);
        if (closeIdx < 0) {
            return src;
        }
        var body = src.substring(4, closeIdx);
        if (body.indexOf(':') >= 0) {
            return src.substring(closeIdx + 5);
        }
        return src;
    }

    /**
     * 生成稳定的标题锚点 ID。
     */
    function makeHeadingSlug(rawText, index) {
        var clean = String(rawText || '')
            .replace(/[`*_~=#<>[\]()!|]/g, '')
            .trim()
            .toLowerCase()
            .replace(/\s+/g, '-')
            .replace(/[^\w\u4e00-\u9fa5-]/g, '');
        return 'md-h-' + index + (clean ? '-' + clean.substring(0, 32) : '');
    }

    /**
     * 解析单行内的 Typora / Markdown 行内语法并输出安全 HTML。
     */
    function parseInline(rawText, classPrefix) {
        if (!rawText) {
            return '';
        }
        var pfx = classPrefix || 'md';
        var text = String(rawText);

        // 1. 保护反斜杠转义符号
        var escapedChars = [];
        text = text.replace(/\\([\\`*_~=#+\-.!|[\]()<>])/g, function (_, ch) {
            var id = escapedChars.length;
            escapedChars.push(escapeHtml(ch));
            return '\u0000ESC' + id + '\u0000';
        });

        // 2. 优先提取行内代码片段（支持双反引号与单反引号），内部原样转义不解析格式
        var codeSpans = [];
        text = text.replace(/``([^`\n]+?)``|`([^`\n]+?)`/g, function (_, dbl, sgl) {
            var codeContent = dbl !== undefined ? dbl : sgl;
            var id = codeSpans.length;
            codeSpans.push('<code class="' + pfx + '-inline-code">' + escapeHtml(codeContent) + '</code>');
            return '\u0000CODE' + id + '\u0000';
        });

        // 3. 提取图片与超链接占位，防止 URL 中的下划线或星号被斜体规则破坏
        var mediaTokens = [];
        text = text.replace(/!\[([^\]]*)]\(([^)\s]+)(?:\s+"([^"]*)")?\)/g, function (_, alt, url, title) {
            var safeSrc = sanitizeUrl(url, true);
            var id = mediaTokens.length;
            if (!safeSrc) {
                mediaTokens.push(escapeHtml(alt || ''));
            } else {
                var titleAttr = title ? ' title="' + escapeHtml(title) + '"' : '';
                mediaTokens.push(
                    '<img class="' + pfx + '-img" src="' + safeSrc + '" alt="' + escapeHtml(alt || '') + '"' + titleAttr + ' loading="lazy">'
                );
            }
            return '\u0000MEDIA' + id + '\u0000';
        });

        text = text.replace(/\[([^\]]+)]\(([^)\s]+)(?:\s+"([^"]*)")?\)/g, function (_, label, url, title) {
            var safeHref = sanitizeUrl(url, false);
            var renderedLabel = parseInlineFormattingOnly(escapeHtml(label), pfx);
            var id = mediaTokens.length;
            if (!safeHref) {
                mediaTokens.push(renderedLabel);
            } else {
                var isAnchor = safeHref.charAt(0) === '#';
                var extAttrs = isAnchor ? '' : ' target="_blank" rel="noopener noreferrer"';
                var titleAttr = title ? ' title="' + escapeHtml(title) + '"' : '';
                mediaTokens.push(
                    '<a class="' + pfx + '-link" href="' + safeHref + '"' + titleAttr + extAttrs + '>' + renderedLabel + '</a>'
                );
            }
            return '\u0000MEDIA' + id + '\u0000';
        });

        // 4. 全量 HTML 转义剩余普通文本，杜绝任何恶意标签注入
        text = escapeHtml(text);

        // 5. 安全放行无属性 Typora 常用内联标签：<u>下划线</u>、<kbd>按键</kbd>、<br>
        text = text.replace(/&lt;br\s*\/?&gt;/gi, '<br>');
        text = text.replace(/&lt;u&gt;([\s\S]*?)&lt;\/u&gt;/gi, '<u>$1</u>');
        text = text.replace(/&lt;kbd&gt;([\s\S]*?)&lt;\/kbd&gt;/gi, '<kbd class="' + pfx + '-kbd">$1</kbd>');

        // 6. 裸 URL 自动转可点击安全链接
        text = text.replace(/(^|[\s(（\[【])(https?:\/\/[^\s<>&"']+)/g, function (_, lead, rawUrl) {
            var safeHref = sanitizeUrl(rawUrl, false);
            if (!safeHref) {
                return lead + rawUrl;
            }
            var id = mediaTokens.length;
            mediaTokens.push(
                '<a class="' + pfx + '-link" href="' + safeHref + '" target="_blank" rel="noopener noreferrer">' + safeHref + '</a>'
            );
            return lead + '\u0000MEDIA' + id + '\u0000';
        });

        // 7. 应用粗斜体、删除线与 Typora 高亮
        text = parseInlineFormattingOnly(text, pfx);

        // 8. 还原链接/图片、行内代码与转义字符占位
        text = text.replace(/\u0000MEDIA(\d+)\u0000/g, function (_, idx) {
            return mediaTokens[Number(idx)] || '';
        });
        text = text.replace(/\u0000CODE(\d+)\u0000/g, function (_, idx) {
            return codeSpans[Number(idx)] || '';
        });
        text = text.replace(/\u0000ESC(\d+)\u0000/g, function (_, idx) {
            return escapedChars[Number(idx)] || '';
        });
        return text;
    }

    /**
     * 对已完成 HTML 转义的文本执行粗体、斜体、删除线与 ==高亮== 转换。
     */
    function parseInlineFormattingOnly(escapedText, pfx) {
        var s = escapedText;
        s = s.replace(/\*\*\*([^*\n]+?)\*\*\*/g, '<strong><em>$1</em></strong>');
        s = s.replace(/\*\*([^*\n]+?)\*\*/g, '<strong>$1</strong>');
        s = s.replace(/(^|[\s(（\[【>])__([^_\n]+?)__(?=$|[\s).,!?:;，。！？：；)\]】<])/g, '$1<strong>$2</strong>');
        s = s.replace(/~~([^~\n]+?)~~/g, '<del>$1</del>');
        s = s.replace(/==([^=\n]+?)==/g, '<mark class="' + pfx + '-mark">$1</mark>');
        s = s.replace(/(^|[^*])\*([^*\s][^*\n]*?)\*(?!\*)/g, '$1<em>$2</em>');
        s = s.replace(/(^|[\s(（\[【>])_([^_\s][^_\n]*?)_(?=$|[\s).,!?:;，。！？：；)\]】<])/g, '$1<em>$2</em>');
        return s;
    }

    /**
     * 判断是否为表格对齐分隔行（如 | :--- | :---: | ---: |）。
     */
    function isTableSeparatorLine(line) {
        if (!line || line.indexOf('|') < 0) {
            return false;
        }
        return /^\|?(?:\s*:?-{2,}:?\s*\|)+\s*:?-{2,}:?\s*\|?$/.test(line.trim());
    }

    /**
     * 按未转义管道符切分表格行单元格，还原单元格内的 \| 转义。
     */
    function splitTableCells(line) {
        var trimmed = line.trim();
        if (trimmed.charAt(0) === '|') {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.charAt(trimmed.length - 1) === '|' && trimmed.charAt(trimmed.length - 2) !== '\\') {
            trimmed = trimmed.substring(0, trimmed.length - 1);
        }
        var placeholder = '\u0000PIPE\u0000';
        var safe = trimmed.replace(/\\\|/g, placeholder);
        return safe.split('|').map(function (cell) {
            return cell.split(placeholder).join('|').trim();
        });
    }

    /**
     * 解析表格各列对齐方向。
     */
    function parseTableAlignments(sepLine) {
        return splitTableCells(sepLine).map(function (col) {
            var left = col.charAt(0) === ':';
            var right = col.charAt(col.length - 1) === ':';
            if (left && right) {
                return 'center';
            }
            if (right) {
                return 'right';
            }
            return 'left';
        });
    }

    /**
     * 匹配列表行（支持无序列表、有序列表及 Typora 任务复选列表）。
     */
    function matchListItem(rawLine) {
        var m = /^(\s*)([-*+]|\d+\.)\s+(.*)$/.exec(rawLine);
        if (!m) {
            return null;
        }
        var indentSpaces = m[1].replace(/\t/g, '    ').length;
        var marker = m[2];
        var content = m[3];
        var ordered = /^\d+\.$/.test(marker);
        var startNum = ordered ? parseInt(marker, 10) : 1;
        var taskMatch = /^\[([ xX])]\s+(.*)$/.exec(content);
        var isTask = Boolean(taskMatch);
        var checked = isTask && taskMatch[1].toLowerCase() === 'x';
        if (isTask) {
            content = taskMatch[2];
        }
        return {
            indent: indentSpaces,
            ordered: ordered,
            start: startNum,
            isTask: isTask,
            checked: checked,
            content: content
        };
    }

    /**
     * 递归构建支持嵌套缩进与任务清单的 HTML 列表。
     */
    function renderListItems(items, startIndex, baseIndent, pfx) {
        var first = items[startIndex];
        var tag = first.ordered ? 'ol' : 'ul';
        var listCls = pfx + '-list' + (first.isTask ? ' ' + pfx + '-task-list' : '');
        var startAttr = (first.ordered && first.start > 1) ? ' start="' + first.start + '"' : '';
        var html = '<' + tag + ' class="' + listCls + '"' + startAttr + '>';
        var i = startIndex;

        while (i < items.length) {
            var cur = items[i];
            if (cur.indent < baseIndent) {
                break;
            }
            if (i > startIndex && cur.indent === baseIndent && cur.ordered !== first.ordered) {
                break;
            }
            var itemCls = cur.isTask
                ? ' class="' + pfx + '-task-item' + (cur.checked ? ' is-checked' : '') + '"'
                : '';
            html += '<li' + itemCls + '>';
            if (cur.isTask) {
                html += '<span class="' + pfx + '-task-box" aria-hidden="true">' + (cur.checked ? '✓' : '') + '</span>';
                html += '<span class="' + pfx + '-task-label">' + parseInline(cur.content, pfx) + '</span>';
            } else {
                html += parseInline(cur.content, pfx);
            }
            i++;
            if (i < items.length && items[i].indent > cur.indent) {
                var nested = renderListItems(items, i, items[i].indent, pfx);
                html += nested.html;
                i = nested.nextIndex;
            }
            html += '</li>';
        }

        html += '</' + tag + '>';
        return { html: html, nextIndex: i };
    }

    /**
     * 判断当前行是否为新的块级语法起始行（用于终止普通段落合并）。
     */
    function isBlockBoundary(lines, idx) {
        var raw = lines[idx];
        var trimmed = raw.trim();
        if (!trimmed) {
            return true;
        }
        if (/^(?:```|~~~)/.test(trimmed)) {
            return true;
        }
        if (/^#{1,6}\s+/.test(trimmed)) {
            return true;
        }
        if (/^(?:[-*_]\s*){3,}$/.test(trimmed)) {
            return true;
        }
        if (/^\[toc]$/i.test(trimmed)) {
            return true;
        }
        if (trimmed.charAt(0) === '>') {
            return true;
        }
        if (matchListItem(raw)) {
            return true;
        }
        if (trimmed.indexOf('|') >= 0 && idx + 1 < lines.length && isTableSeparatorLine(lines[idx + 1])) {
            return true;
        }
        return false;
    }

    /**
     * 将完整 Typora / Markdown 源码解析为安全 HTML 字符串。
     *
     * @param {string} rawMarkdown 原始 Markdown 文本
     * @param {object} [options]   可选配置：{ classPrefix: 'md' | 'gt-md', enableCopyBtn: boolean }
     * @returns {string}           安全 HTML 片段
     */
    function render(rawMarkdown, options) {
        if (!rawMarkdown || !String(rawMarkdown).trim()) {
            return '';
        }
        var opts = options || {};
        var pfx = opts.classPrefix || 'md';
        var enableCopyBtn = Boolean(opts.enableCopyBtn);

        var normalized = stripFrontMatter(String(rawMarkdown).replace(/\r\n/g, '\n').replace(/\r/g, '\n'));
        var lines = normalized.split('\n');

        // 预先扫描所有标题以支撑 [TOC] 自动目录与锚点跳转
        var headings = [];
        var scanFence = false;
        var scanFenceMarker = '';
        for (var s = 0; s < lines.length; s++) {
            var st = lines[s].trim();
            if (!scanFence && (st.indexOf('```') === 0 || st.indexOf('~~~') === 0)) {
                scanFence = true;
                scanFenceMarker = st.substring(0, 3);
                continue;
            }
            if (scanFence) {
                if (st.indexOf(scanFenceMarker) === 0) {
                    scanFence = false;
                }
                continue;
            }
            var hm = /^(#{1,6})\s+(.+?)\s*#*$/.exec(st);
            if (hm) {
                var lvl = hm[1].length;
                var rawTitle = hm[2];
                headings.push({
                    lineIndex: s,
                    level: lvl,
                    raw: rawTitle,
                    id: makeHeadingSlug(rawTitle, headings.length + 1)
                });
            }
        }
        var headingByLine = {};
        headings.forEach(function (h) {
            headingByLine[h.lineIndex] = h;
        });

        var blocks = [];
        var i = 0;
        while (i < lines.length) {
            var rawLine = lines[i];
            var trimmed = rawLine.trim();

            if (!trimmed) {
                i++;
                continue;
            }

            // 1. 围栏代码块 ```lang 或 ~~~lang
            if (trimmed.indexOf('```') === 0 || trimmed.indexOf('~~~') === 0) {
                var fence = trimmed.substring(0, 3);
                var lang = trimmed.substring(3).trim().split(/\s+/)[0] || '';
                var codeLines = [];
                i++;
                while (i < lines.length && lines[i].trim().indexOf(fence) !== 0) {
                    codeLines.push(lines[i]);
                    i++;
                }
                if (i < lines.length) {
                    i++;
                }
                var codeRaw = codeLines.join('\n');
                var langLabel = lang ? escapeHtml(lang.toUpperCase()) : 'CODE';
                var copyBtnHtml = enableCopyBtn
                    ? '<button type="button" class="' + pfx + '-copy-btn" data-md-copy="true">复制代码</button>'
                    : '';
                blocks.push(
                    '<div class="' + pfx + '-codeblock">' +
                        '<div class="' + pfx + '-code-head">' +
                            '<span class="' + pfx + '-code-lang">' + langLabel + '</span>' +
                            copyBtnHtml +
                        '</div>' +
                        '<pre class="' + pfx + '-pre"><code>' + escapeHtml(codeRaw) + '</code></pre>' +
                    '</div>'
                );
                continue;
            }

            // 2. Typora [TOC] 自动目录块
            if (/^\[toc]$/i.test(trimmed)) {
                var tocItems = headings.filter(function (h) { return h.level <= 4; });
                if (tocItems.length > 0) {
                    var minLvl = tocItems.reduce(function (m, h) { return Math.min(m, h.level); }, 6);
                    var tocHtml = '<nav class="' + pfx + '-toc" aria-label="内容目录">' +
                        '<div class="' + pfx + '-toc-title">📑 目录导航</div>' +
                        '<ul class="' + pfx + '-toc-list">';
                    tocItems.forEach(function (h) {
                        var depth = h.level - minLvl;
                        tocHtml += '<li class="' + pfx + '-toc-item ' + pfx + '-toc-depth-' + depth + '">' +
                            '<a href="#' + h.id + '">' + parseInline(h.raw, pfx) + '</a></li>';
                    });
                    tocHtml += '</ul></nav>';
                    blocks.push(tocHtml);
                }
                i++;
                continue;
            }

            // 3. ATX 标题 # ~ ######
            if (headingByLine[i]) {
                var hMeta = headingByLine[i];
                var hTag = 'h' + hMeta.level;
                blocks.push(
                    '<' + hTag + ' id="' + hMeta.id + '" class="' + pfx + '-heading ' + pfx + '-h' + hMeta.level + '">' +
                        parseInline(hMeta.raw, pfx) +
                    '</' + hTag + '>'
                );
                i++;
                continue;
            }

            // 4. 水平分割线 --- / *** / ___
            if (/^(?:[-*_]\s*){3,}$/.test(trimmed)) {
                blocks.push('<hr class="' + pfx + '-hr">');
                i++;
                continue;
            }

            // 5. GFM / Typora 表格
            if (trimmed.indexOf('|') >= 0 && i + 1 < lines.length && isTableSeparatorLine(lines[i + 1])) {
                var headers = splitTableCells(lines[i]);
                var aligns = parseTableAlignments(lines[i + 1]);
                i += 2;
                var bodyRows = [];
                while (i < lines.length) {
                    var rowTrim = lines[i].trim();
                    if (!rowTrim || rowTrim.indexOf('|') < 0 || /^(?:```|~~~|#|>)/.test(rowTrim)) {
                        break;
                    }
                    bodyRows.push(splitTableCells(lines[i]));
                    i++;
                }
                var tbl = '<div class="' + pfx + '-table-wrap"><table class="' + pfx + '-table"><thead><tr>';
                headers.forEach(function (cell, colIdx) {
                    var align = aligns[colIdx] || 'left';
                    tbl += '<th style="text-align:' + align + ';">' + parseInline(cell, pfx) + '</th>';
                });
                tbl += '</tr></thead>';
                if (bodyRows.length > 0) {
                    tbl += '<tbody>';
                    bodyRows.forEach(function (row) {
                        tbl += '<tr>';
                        for (var c = 0; c < headers.length; c++) {
                            var align = aligns[c] || 'left';
                            var val = c < row.length ? row[c] : '';
                            tbl += '<td style="text-align:' + align + ';">' + parseInline(val, pfx) + '</td>';
                        }
                        tbl += '</tr>';
                    });
                    tbl += '</tbody>';
                }
                tbl += '</table></div>';
                blocks.push(tbl);
                continue;
            }

            // 6. 引用块与 Typora / GitHub 提示框（> [!NOTE] 等）
            if (trimmed.charAt(0) === '>') {
                var quoteLines = [];
                while (i < lines.length && lines[i].trim().charAt(0) === '>') {
                    quoteLines.push(lines[i].trim().replace(/^>\s?/, ''));
                    i++;
                }
                var firstQuote = quoteLines[0] ? quoteLines[0].trim() : '';
                var calloutMatch = /^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*(.*)$/i.exec(firstQuote);
                if (calloutMatch) {
                    var cKey = calloutMatch[1].toUpperCase();
                    var cMeta = CALLOUT_META[cKey] || CALLOUT_META.NOTE;
                    var customTitle = calloutMatch[2].trim();
                    var bodyLines = quoteLines.slice(1);
                    var innerHtml = render(bodyLines.join('\n'), opts);
                    blocks.push(
                        '<div class="' + pfx + '-callout ' + pfx + '-callout--' + cMeta.cls + '">' +
                            '<div class="' + pfx + '-callout-title">' +
                                '<span>' + cMeta.icon + '</span>' +
                                '<span>' + (customTitle ? parseInline(customTitle, pfx) : cMeta.title) + '</span>' +
                            '</div>' +
                            (innerHtml ? '<div class="' + pfx + '-callout-body">' + innerHtml + '</div>' : '') +
                        '</div>'
                    );
                } else {
                    blocks.push(
                        '<blockquote class="' + pfx + '-blockquote">' +
                            render(quoteLines.join('\n'), opts) +
                        '</blockquote>'
                    );
                }
                continue;
            }

            // 7. 无序列表 / 有序列表 / 任务清单
            if (matchListItem(rawLine)) {
                var collected = [];
                while (i < lines.length) {
                    var li = matchListItem(lines[i]);
                    if (!li) {
                        break;
                    }
                    collected.push(li);
                    i++;
                }
                var baseIndent = collected.reduce(function (m, item) {
                    return Math.min(m, item.indent);
                }, collected[0].indent);
                var listOut = 0;
                while (listOut < collected.length) {
                    var renderedList = renderListItems(collected, listOut, baseIndent, pfx);
                    blocks.push(renderedList.html);
                    listOut = renderedList.nextIndex;
                }
                continue;
            }

            // 8. 常规段落（段内单换行转换为 <br>，符合中文 Typora 书写直觉）
            var paraLines = [];
            while (i < lines.length && !isBlockBoundary(lines, i)) {
                paraLines.push(parseInline(lines[i].trim(), pfx));
                i++;
            }
            if (paraLines.length > 0) {
                blocks.push('<p class="' + pfx + '-p">' + paraLines.join('<br>') + '</p>');
            }
        }

        return blocks.join('\n');
    }

    /**
     * 统计 Markdown 文本有效字符数与行数（供后台编辑器状态栏实时展示）。
     */
    function countStats(rawMarkdown) {
        var text = String(rawMarkdown || '');
        var trimmed = text.trim();
        if (!trimmed) {
            return { chars: 0, lines: 0 };
        }
        var normalized = text.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
        return {
            chars: normalized.replace(/\s+/g, '').length,
            lines: normalized.split('\n').length
        };
    }

    global.TyporaMarkdown = {
        render: render,
        countStats: countStats
    };
})(window);
