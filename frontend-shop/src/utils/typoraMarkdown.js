/**
 * Web 前台商城纯离线 Typora / GFM Markdown 安全解析与渲染工具（零第三方依赖，防 XSS 注入）。
 * 与管理后台商品详情预览引擎保持 100% 语法对齐，输出 .gt-md-* 流金（Gilt）主题语义类名。
 */

const CALLOUT_META = {
  NOTE: { cls: 'note', icon: 'ℹ️', title: '说明' },
  TIP: { cls: 'tip', icon: '💡', title: '实用提示' },
  IMPORTANT: { cls: 'important', icon: '📌', title: '重要须知' },
  WARNING: { cls: 'warning', icon: '⚠️', title: '注意事项' },
  CAUTION: { cls: 'caution', icon: '🚨', title: '必读提醒' }
}

/**
 * 全量转义不可信 HTML 特殊字符。
 */
export function escapeHtml(str) {
  if (!str) return ''
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function decodeBasicEntities(str) {
  return String(str || '')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
}

/**
 * 校验并净化链接或图片地址，拦截 javascript: / data: / vbscript: 及后台路径。
 */
function sanitizeUrl(rawUrl, isImage) {
  if (!rawUrl) return null
  const decoded = decodeBasicEntities(rawUrl).replace(/[\u0000-\u001F\u007F\s]+/g, '').trim()
  if (!decoded) return null
  const lower = decoded.toLowerCase()
  if (lower.startsWith('https://') || lower.startsWith('http://')) {
    return escapeHtml(decoded)
  }
  if (!isImage && lower.startsWith('mailto:')) {
    return escapeHtml(decoded)
  }
  if (!isImage && decoded.startsWith('#') && decoded.length > 1) {
    return escapeHtml(decoded)
  }
  if (decoded.startsWith('/') && !decoded.startsWith('//') && !lower.startsWith('/admin')) {
    return escapeHtml(decoded)
  }
  return null
}

/**
 * 剥离文档顶部可选的 YAML Front Matter。
 */
function stripFrontMatter(src) {
  if (!src.startsWith('---\n')) return src
  const closeIdx = src.indexOf('\n---\n', 4)
  if (closeIdx < 0) return src
  const body = src.substring(4, closeIdx)
  return body.includes(':') ? src.substring(closeIdx + 5) : src
}

function makeHeadingSlug(rawText, index) {
  const clean = String(rawText || '')
    .replace(/[`*_~=#<>[\]()!|]/g, '')
    .trim()
    .toLowerCase()
    .replace(/\s+/g, '-')
    .replace(/[^\w\u4e00-\u9fa5-]/g, '')
  return `md-h-${index}${clean ? '-' + clean.substring(0, 32) : ''}`
}

function parseInlineFormattingOnly(escapedText, pfx) {
  let s = escapedText
  s = s.replace(/\*\*\*([^*\n]+?)\*\*\*/g, '<strong><em>$1</em></strong>')
  s = s.replace(/\*\*([^*\n]+?)\*\*/g, '<strong>$1</strong>')
  s = s.replace(/(^|[\s(（\[【>])__([^_\n]+?)__(?=$|[\s).,!?:;，。！？：；)\]】<])/g, '$1<strong>$2</strong>')
  s = s.replace(/~~([^~\n]+?)~~/g, '<del>$1</del>')
  s = s.replace(/==([^=\n]+?)==/g, `<mark class="${pfx}-mark">$1</mark>`)
  s = s.replace(/(^|[^*])\*([^*\s][^*\n]*?)\*(?!\*)/g, '$1<em>$2</em>')
  s = s.replace(/(^|[\s(（\[【>])_([^_\s][^_\n]*?)_(?=$|[\s).,!?:;，。！？：；)\]】<])/g, '$1<em>$2</em>')
  return s
}

function parseInline(rawText, pfx) {
  if (!rawText) return ''
  let text = String(rawText)

  // 1. 保护反斜杠转义符号
  const escapedChars = []
  text = text.replace(/\\([\\`*_~=#+\-.!|[\]()<>])/g, (_, ch) => {
    const id = escapedChars.length
    escapedChars.push(escapeHtml(ch))
    return `\u0000ESC${id}\u0000`
  })

  // 2. 提取行内代码占位，避免内部字符被粗斜体规则误伤
  const codeSpans = []
  text = text.replace(/``([^`\n]+?)``|`([^`\n]+?)`/g, (_, dbl, sgl) => {
    const content = dbl !== undefined ? dbl : sgl
    const id = codeSpans.length
    codeSpans.push(`<code class="${pfx}-inline-code">${escapeHtml(content)}</code>`)
    return `\u0000CODE${id}\u0000`
  })

  // 3. 提取图片与链接占位
  const mediaTokens = []
  text = text.replace(/!\[([^\]]*)]\(([^)\s]+)(?:\s+"([^"]*)")?\)/g, (_, alt, url, title) => {
    const safeSrc = sanitizeUrl(url, true)
    const id = mediaTokens.length
    if (!safeSrc) {
      mediaTokens.push(escapeHtml(alt || ''))
    } else {
      const titleAttr = title ? ` title="${escapeHtml(title)}"` : ''
      mediaTokens.push(
        `<img class="${pfx}-img" src="${safeSrc}" alt="${escapeHtml(alt || '')}"${titleAttr} loading="lazy">`
      )
    }
    return `\u0000MEDIA${id}\u0000`
  })

  text = text.replace(/\[([^\]]+)]\(([^)\s]+)(?:\s+"([^"]*)")?\)/g, (_, label, url, title) => {
    const safeHref = sanitizeUrl(url, false)
    const renderedLabel = parseInlineFormattingOnly(escapeHtml(label), pfx)
    const id = mediaTokens.length
    if (!safeHref) {
      mediaTokens.push(renderedLabel)
    } else {
      const isAnchor = safeHref.startsWith('#')
      const extAttrs = isAnchor ? '' : ' target="_blank" rel="noopener noreferrer"'
      const titleAttr = title ? ` title="${escapeHtml(title)}"` : ''
      mediaTokens.push(
        `<a class="${pfx}-link" href="${safeHref}"${titleAttr}${extAttrs}>${renderedLabel}</a>`
      )
    }
    return `\u0000MEDIA${id}\u0000`
  })

  // 4. 全量 HTML 转义普通文本
  text = escapeHtml(text)

  // 5. 放行无属性 Typora 常用内联标签（下划线、键盘键、换行）
  text = text.replace(/&lt;br\s*\/?&gt;/gi, '<br>')
  text = text.replace(/&lt;u&gt;([\s\S]*?)&lt;\/u&gt;/gi, '<u>$1</u>')
  text = text.replace(/&lt;kbd&gt;([\s\S]*?)&lt;\/kbd&gt;/gi, `<kbd class="${pfx}-kbd">$1</kbd>`)

  // 6. 裸 URL 自动链接
  text = text.replace(/(^|[\s(（\[【])(https?:\/\/[^\s<>&"']+)/g, (_, lead, rawUrl) => {
    const safeHref = sanitizeUrl(rawUrl, false)
    if (!safeHref) return lead + rawUrl
    const id = mediaTokens.length
    mediaTokens.push(
      `<a class="${pfx}-link" href="${safeHref}" target="_blank" rel="noopener noreferrer">${safeHref}</a>`
    )
    return `${lead}\u0000MEDIA${id}\u0000`
  })

  // 7. 行内粗斜体、删除线、Typora 高亮
  text = parseInlineFormattingOnly(text, pfx)

  // 8. 还原占位符
  text = text.replace(/\u0000MEDIA(\d+)\u0000/g, (_, idx) => mediaTokens[Number(idx)] || '')
  text = text.replace(/\u0000CODE(\d+)\u0000/g, (_, idx) => codeSpans[Number(idx)] || '')
  text = text.replace(/\u0000ESC(\d+)\u0000/g, (_, idx) => escapedChars[Number(idx)] || '')
  return text
}

function isTableSeparatorLine(line) {
  if (!line || !line.includes('|')) return false
  return /^\|?(?:\s*:?-{2,}:?\s*\|)+\s*:?-{2,}:?\s*\|?$/.test(line.trim())
}

function splitTableCells(line) {
  let trimmed = line.trim()
  if (trimmed.startsWith('|')) trimmed = trimmed.substring(1)
  if (trimmed.endsWith('|') && !trimmed.endsWith('\\|')) {
    trimmed = trimmed.substring(0, trimmed.length - 1)
  }
  const placeholder = '\u0000PIPE\u0000'
  return trimmed
    .replace(/\\\|/g, placeholder)
    .split('|')
    .map((cell) => cell.split(placeholder).join('|').trim())
}

function parseTableAlignments(sepLine) {
  return splitTableCells(sepLine).map((col) => {
    const left = col.startsWith(':')
    const right = col.endsWith(':')
    if (left && right) return 'center'
    if (right) return 'right'
    return 'left'
  })
}

function matchListItem(rawLine) {
  const m = /^(\s*)([-*+]|\d+\.)\s+(.*)$/.exec(rawLine)
  if (!m) return null
  const indent = m[1].replace(/\t/g, '    ').length
  const marker = m[2]
  let content = m[3]
  const ordered = /^\d+\.$/.test(marker)
  const start = ordered ? parseInt(marker, 10) : 1
  const taskMatch = /^\[([ xX])]\s+(.*)$/.exec(content)
  const isTask = Boolean(taskMatch)
  const checked = isTask && taskMatch[1].toLowerCase() === 'x'
  if (isTask) content = taskMatch[2]
  return { indent, ordered, start, isTask, checked, content }
}

function renderListItems(items, startIndex, baseIndent, pfx) {
  const first = items[startIndex]
  const tag = first.ordered ? 'ol' : 'ul'
  const listCls = `${pfx}-list${first.isTask ? ` ${pfx}-task-list` : ''}`
  const startAttr = first.ordered && first.start > 1 ? ` start="${first.start}"` : ''
  let html = `<${tag} class="${listCls}"${startAttr}>`
  let i = startIndex

  while (i < items.length) {
    const cur = items[i]
    if (cur.indent < baseIndent) break
    if (i > startIndex && cur.indent === baseIndent && cur.ordered !== first.ordered) break

    const itemCls = cur.isTask
      ? ` class="${pfx}-task-item${cur.checked ? ' is-checked' : ''}"`
      : ''
    html += `<li${itemCls}>`
    if (cur.isTask) {
      html += `<span class="${pfx}-task-box" aria-hidden="true">${cur.checked ? '✓' : ''}</span>`
      html += `<span class="${pfx}-task-label">${parseInline(cur.content, pfx)}</span>`
    } else {
      html += parseInline(cur.content, pfx)
    }
    i++
    if (i < items.length && items[i].indent > cur.indent) {
      const nested = renderListItems(items, i, items[i].indent, pfx)
      html += nested.html
      i = nested.nextIndex
    }
    html += '</li>'
  }

  html += `</${tag}>`
  return { html, nextIndex: i }
}

function isBlockBoundary(lines, idx) {
  const raw = lines[idx]
  const trimmed = raw.trim()
  if (!trimmed) return true
  if (/^(?:```|~~~)/.test(trimmed)) return true
  if (/^#{1,6}\s+/.test(trimmed)) return true
  if (/^(?:[-*_]\s*){3,}$/.test(trimmed)) return true
  if (/^\[toc]$/i.test(trimmed)) return true
  if (trimmed.startsWith('>')) return true
  if (matchListItem(raw)) return true
  if (trimmed.includes('|') && idx + 1 < lines.length && isTableSeparatorLine(lines[idx + 1])) return true
  return false
}

/**
 * 将商品详情 Typora / Markdown 文本编译为流金主题安全 HTML。
 *
 * @param {string} rawMarkdown 原始 Markdown 文本
 * @returns {string}           安全 HTML 字符串
 */
export function renderTyporaMarkdown(rawMarkdown) {
  if (!rawMarkdown || !String(rawMarkdown).trim()) return ''
  const pfx = 'gt-md'
  const normalized = stripFrontMatter(String(rawMarkdown).replace(/\r\n/g, '\n').replace(/\r/g, '\n'))
  const lines = normalized.split('\n')

  // 预扫描标题以支持 [TOC] 与锚点定位
  const headings = []
  let scanFence = false
  let scanFenceMarker = ''
  for (let s = 0; s < lines.length; s++) {
    const st = lines[s].trim()
    if (!scanFence && (st.startsWith('```') || st.startsWith('~~~'))) {
      scanFence = true
      scanFenceMarker = st.substring(0, 3)
      continue
    }
    if (scanFence) {
      if (st.startsWith(scanFenceMarker)) scanFence = false
      continue
    }
    const hm = /^(#{1,6})\s+(.+?)\s*#*$/.exec(st)
    if (hm) {
      headings.push({
        lineIndex: s,
        level: hm[1].length,
        raw: hm[2],
        id: makeHeadingSlug(hm[2], headings.length + 1)
      })
    }
  }
  const headingByLine = Object.fromEntries(headings.map((h) => [h.lineIndex, h]))

  const blocks = []
  let i = 0
  while (i < lines.length) {
    const rawLine = lines[i]
    const trimmed = rawLine.trim()
    if (!trimmed) {
      i++
      continue
    }

    // 1. 围栏代码块（带复制按钮）
    if (trimmed.startsWith('```') || trimmed.startsWith('~~~')) {
      const fence = trimmed.substring(0, 3)
      const lang = trimmed.substring(3).trim().split(/\s+/)[0] || ''
      const codeLines = []
      i++
      while (i < lines.length && !lines[i].trim().startsWith(fence)) {
        codeLines.push(lines[i])
        i++
      }
      if (i < lines.length) i++
      const codeRaw = codeLines.join('\n')
      const langLabel = lang ? escapeHtml(lang.toUpperCase()) : 'CODE'
      blocks.push(
        `<div class="${pfx}-codeblock">` +
          `<div class="${pfx}-code-head">` +
            `<span class="${pfx}-code-lang">${langLabel}</span>` +
            `<button type="button" class="${pfx}-copy-btn" data-md-copy="true">复制</button>` +
          `</div>` +
          `<pre class="${pfx}-pre"><code>${escapeHtml(codeRaw)}</code></pre>` +
        `</div>`
      )
      continue
    }

    // 2. [TOC] 目录块
    if (/^\[toc]$/i.test(trimmed)) {
      const tocItems = headings.filter((h) => h.level <= 4)
      if (tocItems.length > 0) {
        const minLvl = tocItems.reduce((m, h) => Math.min(m, h.level), 6)
        let tocHtml =
          `<nav class="${pfx}-toc" aria-label="商品详情目录">` +
            `<div class="${pfx}-toc-title">📑 内容目录</div>` +
            `<ul class="${pfx}-toc-list">`
        for (const h of tocItems) {
          const depth = h.level - minLvl
          tocHtml +=
            `<li class="${pfx}-toc-item ${pfx}-toc-depth-${depth}">` +
              `<a href="#${h.id}" data-md-anchor="${h.id}">${parseInline(h.raw, pfx)}</a>` +
            `</li>`
        }
        tocHtml += '</ul></nav>'
        blocks.push(tocHtml)
      }
      i++
      continue
    }

    // 3. ATX 标题
    if (headingByLine[i]) {
      const hMeta = headingByLine[i]
      const hTag = `h${hMeta.level}`
      blocks.push(
        `<${hTag} id="${hMeta.id}" class="${pfx}-heading ${pfx}-h${hMeta.level}">` +
          `${parseInline(hMeta.raw, pfx)}` +
        `</${hTag}>`
      )
      i++
      continue
    }

    // 4. 分割线
    if (/^(?:[-*_]\s*){3,}$/.test(trimmed)) {
      blocks.push(`<hr class="gt-gold-rule ${pfx}-hr">`)
      i++
      continue
    }

    // 5. 管道符表格
    if (trimmed.includes('|') && i + 1 < lines.length && isTableSeparatorLine(lines[i + 1])) {
      const headers = splitTableCells(lines[i])
      const aligns = parseTableAlignments(lines[i + 1])
      i += 2
      const bodyRows = []
      while (i < lines.length) {
        const rowTrim = lines[i].trim()
        if (!rowTrim || !rowTrim.includes('|') || /^(?:```|~~~|#|>)/.test(rowTrim)) break
        bodyRows.push(splitTableCells(lines[i]))
        i++
      }
      let tbl = `<div class="${pfx}-table-wrap"><table class="${pfx}-table"><thead><tr>`
      headers.forEach((cell, colIdx) => {
        const align = aligns[colIdx] || 'left'
        tbl += `<th style="text-align:${align};">${parseInline(cell, pfx)}</th>`
      })
      tbl += '</tr></thead>'
      if (bodyRows.length > 0) {
        tbl += '<tbody>'
        bodyRows.forEach((row) => {
          tbl += '<tr>'
          for (let c = 0; c < headers.length; c++) {
            const align = aligns[c] || 'left'
            const val = c < row.length ? row[c] : ''
            tbl += `<td style="text-align:${align};">${parseInline(val, pfx)}</td>`
          }
          tbl += '</tr>'
        })
        tbl += '</tbody>'
      }
      tbl += '</table></div>'
      blocks.push(tbl)
      continue
    }

    // 6. 引用块与 Typora 提示框
    if (trimmed.startsWith('>')) {
      const quoteLines = []
      while (i < lines.length && lines[i].trim().startsWith('>')) {
        quoteLines.push(lines[i].trim().replace(/^>\s?/, ''))
        i++
      }
      const firstQuote = quoteLines[0] ? quoteLines[0].trim() : ''
      const calloutMatch = /^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*(.*)$/i.exec(firstQuote)
      if (calloutMatch) {
        const cKey = calloutMatch[1].toUpperCase()
        const cMeta = CALLOUT_META[cKey] || CALLOUT_META.NOTE
        const customTitle = calloutMatch[2].trim()
        const innerHtml = renderTyporaMarkdown(quoteLines.slice(1).join('\n'))
        blocks.push(
          `<div class="${pfx}-callout ${pfx}-callout--${cMeta.cls}">` +
            `<div class="${pfx}-callout-title">` +
              `<span>${cMeta.icon}</span>` +
              `<span>${customTitle ? parseInline(customTitle, pfx) : cMeta.title}</span>` +
            `</div>` +
            (innerHtml ? `<div class="${pfx}-callout-body">${innerHtml}</div>` : '') +
          `</div>`
        )
      } else {
        blocks.push(
          `<blockquote class="${pfx}-blockquote">${renderTyporaMarkdown(quoteLines.join('\n'))}</blockquote>`
        )
      }
      continue
    }

    // 7. 列表与任务清单
    if (matchListItem(rawLine)) {
      const collected = []
      while (i < lines.length) {
        const li = matchListItem(lines[i])
        if (!li) break
        collected.push(li)
        i++
      }
      const baseIndent = collected.reduce((m, item) => Math.min(m, item.indent), collected[0].indent)
      let cursor = 0
      while (cursor < collected.length) {
        const renderedList = renderListItems(collected, cursor, baseIndent, pfx)
        blocks.push(renderedList.html)
        cursor = renderedList.nextIndex
      }
      continue
    }

    // 8. 段落
    const paraLines = []
    while (i < lines.length && !isBlockBoundary(lines, i)) {
      paraLines.push(parseInline(lines[i].trim(), pfx))
      i++
    }
    if (paraLines.length > 0) {
      blocks.push(`<p class="${pfx}-p">${paraLines.join('<br>')}</p>`)
    }
  }

  return blocks.join('\n')
}
