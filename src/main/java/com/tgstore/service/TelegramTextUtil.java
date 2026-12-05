package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Telegram 文本安全转义与 Typora / Markdown 跨端兼容转换工具类。
 * <p>确保商品详情录入 Typora（CommonMark + GFM + 高亮/任务清单/提示框）格式文本后：
 * <ul>
 *   <li>后台商品列表与前台商品卡片副标题可提取干净的无语法纯文本摘要；</li>
 *   <li>Telegram 机器人商品详情页可先全量 HTML 转义、再安全渲染受支持的粗斜体/代码/列表标签，严防 HTML 注入与超长截断破签。</li>
 * </ul>
 * </p>
 */
public final class TelegramTextUtil {

    private static final String FENCE_BACKTICK = "```";
    private static final String FENCE_TILDE = "~~~";
    private static final String FRONT_MATTER_FENCE = "---";
    private static final String TOC_MARKER = "[toc]";
    private static final String TG_RULE_LINE = "────────────";
    private static final String TG_BULLET_PREFIX = "• ";
    private static final String TG_TASK_DONE_PREFIX = "✅ ";
    private static final String TG_TASK_TODO_PREFIX = "⬜ ";
    private static final String TG_QUOTE_PREFIX = "▎ ";

    private static final Pattern HEADING_PATTERN = Pattern.compile("^#{1,6}\\s+(.+?)\\s*#*$");
    private static final Pattern HR_PATTERN = Pattern.compile("^(?:[-*_]\\s*){3,}$");
    private static final Pattern TABLE_SEP_PATTERN = Pattern.compile("^\\|?(?:\\s*:?-{2,}:?\\s*\\|)+\\s*:?-{2,}:?\\s*\\|?$");
    private static final Pattern CALLOUT_HEADER_PATTERN =
            Pattern.compile("^\\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\\s*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TASK_ITEM_PATTERN = Pattern.compile("^\\s*(?:[-*+]|\\d+\\.)\\s+\\[([ xX])]\\s+(.*)$");
    private static final Pattern UNORDERED_ITEM_PATTERN = Pattern.compile("^\\s*[-*+]\\s+(.*)$");
    private static final Pattern ORDERED_ITEM_PATTERN = Pattern.compile("^\\s*(\\d+\\.)\\s+(.*)$");

    private static final Pattern IMAGE_INLINE_PATTERN = Pattern.compile("!\\[([^\\]]*)]\\([^)]+\\)");
    private static final Pattern LINK_INLINE_PATTERN = Pattern.compile("\\[([^\\]]+)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)");
    private static final Pattern INLINE_CODE_PATTERN = Pattern.compile("`([^`\\n]+)`");
    private static final Pattern BOLD_AST_PATTERN = Pattern.compile("\\*\\*([^*\\n]+)\\*\\*");
    private static final Pattern STRIKE_PATTERN = Pattern.compile("~~([^~\\n]+)~~");
    private static final Pattern HIGHLIGHT_PATTERN = Pattern.compile("==([^=\\n]+)==");
    private static final Pattern ITALIC_AST_PATTERN = Pattern.compile("(?<!\\*)\\*([^\\s*][^*\\n]*?)\\*(?!\\*)");
    private static final Pattern SAFE_UNDERLINE_ESCAPED_PATTERN = Pattern.compile("&lt;u&gt;(.*?)&lt;/u&gt;");
    private static final Pattern SAFE_BR_ESCAPED_PATTERN = Pattern.compile("&lt;br\\s*/?&gt;", Pattern.CASE_INSENSITIVE);

    private TelegramTextUtil() {
    }

    /**
     * 对任意不可信文本执行 Telegram / HTML 基础实体转义（&amp;、&lt;、&gt;）。
     *
     * @param text 原始文本
     * @return 安全转义后的文本
     */
    public static String escapeHtml(String text) {
        if (text == null) {
            return SettingKeyConstants.EMPTY;
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    /**
     * 从 Typora / Markdown 文本中提取首行有意义的纯文本亮点（用于前台商品金属卡列表副标题兜底）。
     *
     * @param markdown  原始商品描述（支持普通文本或 Typora Markdown）
     * @param maxLength 最大截取长度
     * @return 去除语法标记后的首行摘要
     */
    public static String extractFirstPlainLine(String markdown, int maxLength) {
        List<String> plainLines = extractCleanLines(markdown);
        if (plainLines.isEmpty()) {
            return SettingKeyConstants.EMPTY;
        }
        return truncatePlain(plainLines.get(0), maxLength);
    }

    /**
     * 从 Typora / Markdown 文本中提取多行合并的纯文本摘要（用于管理后台商品表格简要预览）。
     *
     * @param markdown  原始商品描述
     * @param maxLength 最大截取长度
     * @return 紧凑纯文本摘要
     */
    public static String extractPlainSummary(String markdown, int maxLength) {
        List<String> plainLines = extractCleanLines(markdown);
        if (plainLines.isEmpty()) {
            return SettingKeyConstants.EMPTY;
        }
        String joined = String.join(" · ", plainLines);
        return truncatePlain(joined, maxLength);
    }

    /**
     * 将 Typora / Markdown 商品详情安全转换为 Telegram Bot HTML 消息片段。
     * <p>先按整行边界裁剪超长原始文本，再逐行进行 HTML 实体转义与受控标签包装，确保绝不产生未闭合标签或 HTML 注入。</p>
     *
     * @param markdown  原始商品详情文本
     * @param maxLength 允许输出的最大原始字符预算
     * @return 符合 Telegram HTML 解析模式的格式化文本
     */
    public static String renderMarkdownToTelegramHtml(String markdown, int maxLength) {
        if (markdown == null || markdown.isBlank()) {
            return SettingKeyConstants.EMPTY;
        }
        String normalized = stripYamlFrontMatter(markdown.replace("\r\n", OrderConstants.NEWLINE)
                .replace('\r', '\n')).trim();
        if (normalized.isEmpty()) {
            return SettingKeyConstants.EMPTY;
        }

        boolean truncated = false;
        if (maxLength > 0 && normalized.length() > maxLength) {
            int cut = normalized.lastIndexOf('\n', maxLength);
            normalized = (cut > maxLength / 2 ? normalized.substring(0, cut) : normalized.substring(0, maxLength)).trim();
            truncated = true;
        }

        String[] lines = normalized.split(OrderConstants.LINE_SPLIT_REGEX, -1);
        StringBuilder out = new StringBuilder();
        boolean inCodeFence = false;
        String fenceMarker = FENCE_BACKTICK;
        StringBuilder codeBuf = new StringBuilder();

        for (int i = 0; i < lines.length; i++) {
            String rawLine = lines[i];
            String trimmed = rawLine.trim();

            if (!inCodeFence && (trimmed.startsWith(FENCE_BACKTICK) || trimmed.startsWith(FENCE_TILDE))) {
                inCodeFence = true;
                fenceMarker = trimmed.startsWith(FENCE_BACKTICK) ? FENCE_BACKTICK : FENCE_TILDE;
                codeBuf.setLength(0);
                continue;
            }
            if (inCodeFence) {
                if (trimmed.startsWith(fenceMarker)) {
                    appendLine(out, "<pre>" + escapeHtml(codeBuf.toString()) + "</pre>");
                    inCodeFence = false;
                    codeBuf.setLength(0);
                } else {
                    if (codeBuf.length() > 0) {
                        codeBuf.append('\n');
                    }
                    codeBuf.append(rawLine);
                }
                continue;
            }

            if (TOC_MARKER.equals(trimmed.toLowerCase(Locale.ROOT)) || TABLE_SEP_PATTERN.matcher(trimmed).matches()) {
                continue;
            }
            if (HR_PATTERN.matcher(trimmed).matches()) {
                appendLine(out, TG_RULE_LINE);
                continue;
            }

            Matcher headingMatcher = HEADING_PATTERN.matcher(trimmed);
            if (headingMatcher.matches()) {
                appendLine(out, "<b>" + renderTelegramInline(headingMatcher.group(1)) + "</b>");
                continue;
            }

            if (trimmed.startsWith(">")) {
                String quoteBody = trimmed.substring(1).trim();
                Matcher calloutMatcher = CALLOUT_HEADER_PATTERN.matcher(quoteBody);
                if (calloutMatcher.matches()) {
                    String label = resolveCalloutLabel(calloutMatcher.group(1));
                    String tail = calloutMatcher.group(2).trim();
                    appendLine(out, tail.isEmpty()
                            ? "<b>" + label + "</b>"
                            : "<b>" + label + "：</b>" + renderTelegramInline(tail));
                } else if (!quoteBody.isEmpty()) {
                    appendLine(out, TG_QUOTE_PREFIX + renderTelegramInline(quoteBody));
                }
                continue;
            }

            Matcher taskMatcher = TASK_ITEM_PATTERN.matcher(rawLine);
            if (taskMatcher.matches()) {
                boolean checked = !" ".equals(taskMatcher.group(1));
                appendLine(out, (checked ? TG_TASK_DONE_PREFIX : TG_TASK_TODO_PREFIX)
                        + renderTelegramInline(taskMatcher.group(2)));
                continue;
            }

            Matcher ulMatcher = UNORDERED_ITEM_PATTERN.matcher(rawLine);
            if (ulMatcher.matches()) {
                appendLine(out, TG_BULLET_PREFIX + renderTelegramInline(ulMatcher.group(1)));
                continue;
            }

            Matcher olMatcher = ORDERED_ITEM_PATTERN.matcher(rawLine);
            if (olMatcher.matches()) {
                appendLine(out, olMatcher.group(1) + " " + renderTelegramInline(olMatcher.group(2)));
                continue;
            }

            if (trimmed.startsWith("|") && trimmed.endsWith("|") && trimmed.length() > 2) {
                String tableRow = trimmed.substring(1, trimmed.length() - 1).trim();
                String[] cells = tableRow.split("\\s*\\|\\s*");
                List<String> renderedCells = new ArrayList<>(cells.length);
                for (String cell : cells) {
                    renderedCells.add(renderTelegramInline(cell.trim()));
                }
                appendLine(out, String.join(" ｜ ", renderedCells));
                continue;
            }

            appendLine(out, renderTelegramInline(rawLine));
        }

        // 若因裁剪导致代码块未闭合，安全补齐闭合标签
        if (inCodeFence && codeBuf.length() > 0) {
            appendLine(out, "<pre>" + escapeHtml(codeBuf.toString()) + "</pre>");
        }
        if (truncated) {
            appendLine(out, ShopViewConstants.ELLIPSIS);
        }
        return out.toString().trim();
    }

    private static List<String> extractCleanLines(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return List.of();
        }
        String normalized = stripYamlFrontMatter(markdown.replace("\r\n", OrderConstants.NEWLINE)
                .replace('\r', '\n'));
        String[] lines = normalized.split(OrderConstants.LINE_SPLIT_REGEX);
        List<String> result = new ArrayList<>();
        boolean inCodeFence = false;
        String fenceMarker = FENCE_BACKTICK;

        for (String rawLine : lines) {
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!inCodeFence && (trimmed.startsWith(FENCE_BACKTICK) || trimmed.startsWith(FENCE_TILDE))) {
                inCodeFence = true;
                fenceMarker = trimmed.startsWith(FENCE_BACKTICK) ? FENCE_BACKTICK : FENCE_TILDE;
                continue;
            }
            if (inCodeFence) {
                if (trimmed.startsWith(fenceMarker)) {
                    inCodeFence = false;
                } else {
                    result.add(trimmed);
                }
                continue;
            }
            if (TOC_MARKER.equals(trimmed.toLowerCase(Locale.ROOT))
                    || HR_PATTERN.matcher(trimmed).matches()
                    || TABLE_SEP_PATTERN.matcher(trimmed).matches()) {
                continue;
            }
            String cleaned = stripInlineMarkdown(trimmed);
            if (!cleaned.isEmpty()) {
                result.add(cleaned);
            }
        }
        return result;
    }

    private static String stripInlineMarkdown(String line) {
        String s = line;
        Matcher heading = HEADING_PATTERN.matcher(s);
        if (heading.matches()) {
            s = heading.group(1);
        }
        while (s.startsWith(">")) {
            s = s.substring(1).trim();
        }
        Matcher callout = CALLOUT_HEADER_PATTERN.matcher(s);
        if (callout.matches()) {
            s = callout.group(2).trim();
        }
        s = s.replaceFirst("^(?:[-*+]|\\d+\\.)\\s+\\[[ xX]]\\s+", SettingKeyConstants.EMPTY);
        s = s.replaceFirst("^(?:[-*+]|\\d+\\.)\\s+", SettingKeyConstants.EMPTY);
        if (s.startsWith("|") && s.endsWith("|") && s.length() > 2) {
            s = s.substring(1, s.length() - 1).replace("|", " ");
        }
        s = IMAGE_INLINE_PATTERN.matcher(s).replaceAll("$1");
        s = LINK_INLINE_PATTERN.matcher(s).replaceAll("$1");
        s = s.replaceAll("</?u>", SettingKeyConstants.EMPTY)
                .replaceAll("(?i)<br\\s*/?>", " ")
                .replace("**", SettingKeyConstants.EMPTY)
                .replace("~~", SettingKeyConstants.EMPTY)
                .replace("==", SettingKeyConstants.EMPTY)
                .replace("`", SettingKeyConstants.EMPTY);
        s = ITALIC_AST_PATTERN.matcher(s).replaceAll("$1");
        return s.replaceAll("\\s+", " ").trim();
    }

    private static String renderTelegramInline(String raw) {
        if (raw == null || raw.isEmpty()) {
            return SettingKeyConstants.EMPTY;
        }
        // 1. 先提取行内代码占位，防止代码内特殊符号被粗斜体误解析
        List<String> codeTokens = new ArrayList<>();
        Matcher codeMatcher = INLINE_CODE_PATTERN.matcher(raw);
        StringBuilder stage1 = new StringBuilder();
        while (codeMatcher.find()) {
            int idx = codeTokens.size();
            codeTokens.add("<code>" + escapeHtml(codeMatcher.group(1)) + "</code>");
            codeMatcher.appendReplacement(stage1, "\u0000CODE" + idx + "\u0000");
        }
        codeMatcher.appendTail(stage1);

        // 2. 提取 Markdown 超链接占位（仅允许 http/https 安全协议）
        List<String> linkTokens = new ArrayList<>();
        Matcher imageMatcher = IMAGE_INLINE_PATTERN.matcher(stage1.toString());
        String withoutImages = imageMatcher.replaceAll("$1");
        Matcher linkMatcher = LINK_INLINE_PATTERN.matcher(withoutImages);
        StringBuilder stage2 = new StringBuilder();
        while (linkMatcher.find()) {
            String label = escapeHtml(linkMatcher.group(1));
            String url = linkMatcher.group(2).trim();
            String lower = url.toLowerCase(Locale.ROOT);
            String rendered;
            if ((lower.startsWith("https://") || lower.startsWith("http://")) && !url.contains("\"")) {
                rendered = "<a href=\"" + escapeHtml(url) + "\">" + label + "</a>";
            } else {
                rendered = label;
            }
            int idx = linkTokens.size();
            linkTokens.add(rendered);
            linkMatcher.appendReplacement(stage2, "\u0000LINK" + idx + "\u0000");
        }
        linkMatcher.appendTail(stage2);

        // 3. 对剩余全部普通文本执行严格 HTML 转义，随后安全转换受控行内标记
        String escaped = escapeHtml(stage2.toString());
        escaped = SAFE_BR_ESCAPED_PATTERN.matcher(escaped).replaceAll(OrderConstants.NEWLINE);
        escaped = SAFE_UNDERLINE_ESCAPED_PATTERN.matcher(escaped).replaceAll("<u>$1</u>");
        escaped = BOLD_AST_PATTERN.matcher(escaped).replaceAll("<b>$1</b>");
        escaped = STRIKE_PATTERN.matcher(escaped).replaceAll("<s>$1</s>");
        escaped = HIGHLIGHT_PATTERN.matcher(escaped).replaceAll("<u>$1</u>");
        escaped = ITALIC_AST_PATTERN.matcher(escaped).replaceAll("<i>$1</i>");

        for (int i = 0; i < linkTokens.size(); i++) {
            escaped = escaped.replace("\u0000LINK" + i + "\u0000", linkTokens.get(i));
        }
        for (int i = 0; i < codeTokens.size(); i++) {
            escaped = escaped.replace("\u0000CODE" + i + "\u0000", codeTokens.get(i));
        }
        return escaped;
    }

    private static String stripYamlFrontMatter(String normalized) {
        if (!normalized.startsWith(FRONT_MATTER_FENCE + OrderConstants.NEWLINE)) {
            return normalized;
        }
        int endIdx = normalized.indexOf("\n---\n", 4);
        if (endIdx < 0) {
            return normalized;
        }
        String candidate = normalized.substring(4, endIdx);
        if (candidate.contains(":")) {
            return normalized.substring(endIdx + 5);
        }
        return normalized;
    }

    private static String resolveCalloutLabel(String rawType) {
        return switch (rawType.toUpperCase(Locale.ROOT)) {
            case "TIP" -> MessageConstants.TG_MD_CALLOUT_TIP;
            case "IMPORTANT" -> MessageConstants.TG_MD_CALLOUT_IMPORTANT;
            case "WARNING" -> MessageConstants.TG_MD_CALLOUT_WARNING;
            case "CAUTION" -> MessageConstants.TG_MD_CALLOUT_CAUTION;
            default -> MessageConstants.TG_MD_CALLOUT_NOTE;
        };
    }

    private static void appendLine(StringBuilder sb, String line) {
        if (sb.length() > 0) {
            sb.append('\n');
        }
        sb.append(line);
    }

    private static String truncatePlain(String text, int maxLength) {
        if (text == null) {
            return SettingKeyConstants.EMPTY;
        }
        if (maxLength <= 0 || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + ShopViewConstants.ELLIPSIS;
    }
}
