package id.omphub

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

enum class CodeLang { PLAIN, PAWN, CLIKE, JSON, CONFIG, SHELL, YAML, SQL, LUA, MARKUP, MARKDOWN, LOG }

fun codeLangFor(name: String): CodeLang {
    val n = name.lowercase()
    val ext = n.substringAfterLast('.', "")
    return when {
        ext in setOf("pwn", "inc", "p", "pawn") -> CodeLang.PAWN
        ext in setOf("c", "h", "cpp", "hpp", "cc", "cs", "java", "js", "ts", "kt", "kts", "go", "rs") -> CodeLang.CLIKE
        ext == "json" -> CodeLang.JSON
        ext == "log" || (ext == "txt" && n.contains("log")) -> CodeLang.LOG
        ext in setOf("cfg", "ini", "conf", "txt", "properties", "toml", "env") -> CodeLang.CONFIG
        ext in setOf("sh", "bash") -> CodeLang.SHELL
        ext in setOf("yml", "yaml") -> CodeLang.YAML
        ext == "sql" -> CodeLang.SQL
        ext == "lua" -> CodeLang.LUA
        ext in setOf("xml", "html", "htm", "svg", "xaml") -> CodeLang.MARKUP
        ext in setOf("md", "markdown") -> CodeLang.MARKDOWN
        else -> CodeLang.PLAIN
    }
}

private const val MAX_HIGHLIGHT = 300_000

class HighlightHolder(private val lang: CodeLang) {
    private var text: String = ""
    private var view: AnnotatedString = AnnotatedString("")
    private var readyText: String? = null
    private var ready: AnnotatedString? = null

    val hasSpans: Boolean get() = view.spanStyles.isNotEmpty()

    fun offer(src: String, result: AnnotatedString) {
        readyText = src
        ready = result
    }

    fun viewFor(src: String): AnnotatedString {
        if (lang == CodeLang.PLAIN || src.length > MAX_HIGHLIGHT) return AnnotatedString(src)
        val r = ready
        if (r != null && readyText == src) {
            view = r
            text = src
            ready = null
            readyText = null
            return view
        }
        if (src == text) return view
        view = shift(view, text, src)
        text = src
        return view
    }

    private fun shift(old: AnnotatedString, a: String, b: String): AnnotatedString {
        if (old.spanStyles.isEmpty()) return AnnotatedString(b)
        val min = minOf(a.length, b.length)
        var p = 0
        while (p < min && a[p] == b[p]) p++
        var q = 0
        while (q < min - p && a[a.length - 1 - q] == b[b.length - 1 - q]) q++
        val aEnd = a.length - q
        val bEnd = b.length - q
        val delta = b.length - a.length
        val out = ArrayList<AnnotatedString.Range<SpanStyle>>(old.spanStyles.size)
        for (r in old.spanStyles) {
            val s = when {
                r.start >= aEnd -> r.start + delta
                r.start <= p -> r.start
                else -> bEnd
            }
            val e = when {
                r.end <= p -> r.end
                r.end >= aEnd -> r.end + delta
                else -> p
            }
            if (e > s) out.add(AnnotatedString.Range(r.item, s, e))
        }
        return AnnotatedString(b, out)
    }
}

class SyntaxTransformation(private val holder: HighlightHolder) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(holder.viewFor(text.text), OffsetMapping.Identity)
}

@Composable
fun rememberSyntaxTransformation(text: String, lang: CodeLang): VisualTransformation {
    val holder = remember(lang) { HighlightHolder(lang) }
    var version by remember(holder) { mutableIntStateOf(0) }
    LaunchedEffect(holder, text) {
        if (lang == CodeLang.PLAIN || text.length > MAX_HIGHLIGHT) return@LaunchedEffect
        if (holder.hasSpans) delay(300)
        val result = withContext(Dispatchers.Default) { SyntaxHighlighter.highlight(text, lang) }
        holder.offer(text, result)
        version++
    }
    return remember(holder, version) { SyntaxTransformation(holder) }
}

private object Pal {
    val keyword = SpanStyle(color = Color(0xFF569CD6))
    val control = SpanStyle(color = Color(0xFFC586C0))
    val string = SpanStyle(color = Color(0xFFCE9178))
    val number = SpanStyle(color = Color(0xFFB5CEA8))
    val comment = SpanStyle(color = Color(0xFF6A9955))
    val function = SpanStyle(color = Color(0xFFDCDCAA))
    val type = SpanStyle(color = Color(0xFF4EC9B0))
    val variable = SpanStyle(color = Color(0xFF9CDCFE))
    val constant = SpanStyle(color = Color(0xFF4FC1FF))
    val preproc = SpanStyle(color = Color(0xFFC586C0))
    val tag = SpanStyle(color = Color(0xFF569CD6))
    val error = SpanStyle(color = Color(0xFFF14C4C))
    val warn = SpanStyle(color = Color(0xFFCCA700))
    val heading = SpanStyle(color = Color(0xFF569CD6), fontWeight = FontWeight.Bold)
}

private class Spec(
    val lineComments: List<String> = emptyList(),
    val blockStart: String? = null,
    val blockEnd: String? = null,
    val quotes: String = "\"'",
    val keywords: Set<String> = emptySet(),
    val controls: Set<String> = emptySet(),
    val types: Set<String> = emptySet(),
    val constants: Set<String> = emptySet(),
    val ignoreCase: Boolean = false,
    val directives: Boolean = false,
    val dollarVars: Boolean = false,
    val calls: Boolean = true,
    val tags: Boolean = false,
    val upperConst: Boolean = false,
    val jsonKeys: Boolean = false,
    val colonKeys: Boolean = false,
    val dashIdent: Boolean = false
)

private val PAWN = Spec(
    lineComments = listOf("//"),
    blockStart = "/*",
    blockEnd = "*/",
    keywords = setOf(
        "new", "static", "const", "stock", "public", "forward", "native", "enum", "sizeof", "tagof",
        "char", "state", "operator", "assert", "defined", "funcenum", "functag", "var", "decl"
    ),
    controls = setOf("if", "else", "for", "while", "do", "switch", "case", "default", "return", "break", "continue", "exit", "sleep", "goto"),
    constants = setOf("true", "false", "cellmax", "cellmin", "cellbits", "__DATE__", "__TIME__"),
    directives = true,
    tags = true,
    upperConst = true
)

private val CLIKE = Spec(
    lineComments = listOf("//"),
    blockStart = "/*",
    blockEnd = "*/",
    quotes = "\"'`",
    keywords = setOf(
        "int", "long", "short", "float", "double", "char", "void", "unsigned", "signed", "bool", "boolean", "byte",
        "string", "var", "val", "let", "const", "static", "struct", "class", "enum", "union", "typedef", "public",
        "private", "protected", "namespace", "using", "new", "delete", "this", "function", "fun", "def", "import",
        "package", "extends", "implements", "interface", "override", "final", "abstract", "virtual", "async", "await",
        "fn", "pub", "mod", "use", "impl", "trait", "mut", "extern", "inline", "volatile", "sizeof", "typeof", "in",
        "is", "as", "object", "internal", "readonly", "export", "from", "type", "func"
    ),
    controls = setOf(
        "if", "else", "for", "while", "do", "switch", "case", "default", "return", "break", "continue", "try",
        "catch", "finally", "throw", "throws", "goto", "when", "match", "yield"
    ),
    constants = setOf("true", "false", "null", "nullptr", "undefined", "NaN", "nil"),
    directives = true
)

private val JSON = Spec(
    quotes = "\"",
    keywords = setOf("true", "false", "null"),
    calls = false,
    jsonKeys = true
)

private val SHELL = Spec(
    lineComments = listOf("#"),
    quotes = "\"'`",
    controls = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "until", "do", "done", "case", "esac", "in",
        "function", "select", "return", "exit", "break", "continue"
    ),
    keywords = setOf(
        "echo", "export", "local", "source", "cd", "set", "unset", "readonly", "declare", "alias", "eval", "exec",
        "read", "shift", "trap", "test", "printf", "cat", "grep", "sed", "chmod", "mkdir", "rm", "cp", "mv", "ls"
    ),
    constants = setOf("true", "false"),
    dollarVars = true,
    calls = false
)

private val YAML = Spec(
    lineComments = listOf("#"),
    constants = setOf("true", "false", "null", "yes", "no", "on", "off", "True", "False", "Null", "Yes", "No", "On", "Off"),
    calls = false,
    colonKeys = true,
    dashIdent = true
)

private val SQL = Spec(
    lineComments = listOf("--", "#"),
    blockStart = "/*",
    blockEnd = "*/",
    quotes = "'\"`",
    ignoreCase = true,
    keywords = setOf(
        "select", "insert", "into", "values", "update", "set", "delete", "from", "where", "and", "or", "not", "null",
        "is", "in", "like", "between", "join", "inner", "left", "right", "outer", "full", "cross", "on", "group", "by",
        "order", "having", "limit", "offset", "as", "distinct", "union", "all", "create", "table", "alter", "drop",
        "index", "database", "schema", "view", "trigger", "procedure", "function", "primary", "key", "foreign",
        "references", "default", "auto_increment", "unique", "constraint", "if", "exists", "begin", "end", "case",
        "when", "then", "else", "grant", "revoke", "flush", "privileges", "use", "show", "describe", "explain",
        "truncate", "rename", "engine", "charset", "collate", "add", "column", "to", "asc", "desc", "identified",
        "replace", "ignore", "duplicate"
    ),
    types = setOf(
        "int", "integer", "varchar", "text", "datetime", "timestamp", "date", "time", "float", "double", "decimal",
        "bigint", "tinyint", "smallint", "mediumint", "char", "blob", "enum", "unsigned", "longtext", "mediumtext", "bit"
    ),
    constants = setOf("true", "false")
)

private val LUA = Spec(
    lineComments = listOf("--"),
    blockStart = "--[[",
    blockEnd = "]]",
    controls = setOf("if", "then", "else", "elseif", "end", "for", "while", "do", "repeat", "until", "return", "break", "goto", "in"),
    keywords = setOf("local", "function", "and", "or", "not"),
    constants = setOf("true", "false", "nil")
)

private fun AnnotatedString.Builder.mark(style: SpanStyle, start: Int, end: Int) {
    if (end > start) addStyle(style, start, end)
}

private fun nextNonBlank(text: String, from: Int): Char {
    var k = from
    while (k < text.length && (text[k] == ' ' || text[k] == '\t')) k++
    return if (k < text.length) text[k] else '\u0000'
}

private fun scanNumberEnd(text: String, start: Int): Int {
    val n = text.length
    var j = start
    if (text[j] == '0' && j + 1 < n && text[j + 1] in "xXbB") {
        j += 2
        while (j < n && (text[j].isLetterOrDigit() || text[j] == '_')) j++
        return j
    }
    while (j < n && (text[j].isDigit() || text[j] == '_')) j++
    if (j < n && text[j] == '.' && j + 1 < n && text[j + 1].isDigit()) {
        j++
        while (j < n && text[j].isDigit()) j++
    }
    if (j < n && (text[j] == 'e' || text[j] == 'E')) {
        var k = j + 1
        if (k < n && (text[k] == '+' || text[k] == '-')) k++
        if (k < n && text[k].isDigit()) {
            while (k < n && text[k].isDigit()) k++
            j = k
        }
    }
    while (j < n && text[j] in "fFlLuU") j++
    return j
}

private fun scan(text: String, s: Spec): AnnotatedString {
    val n = text.length
    return buildAnnotatedString {
        append(text)
        val bs = s.blockStart
        val be = s.blockEnd
        var i = 0
        var lineStart = true
        while (i < n) {
            val c = text[i]
            if (c == '\n') {
                lineStart = true
                i++
                continue
            }
            if (c == ' ' || c == '\t' || c == '\r') {
                i++
                continue
            }
            val atLineStart = lineStart
            lineStart = false

            if (bs != null && be != null && text.startsWith(bs, i)) {
                val e = text.indexOf(be, i + bs.length)
                val end = if (e < 0) n else e + be.length
                mark(Pal.comment, i, end)
                i = end
                continue
            }

            var lc: String? = null
            for (x in s.lineComments) {
                if (text.startsWith(x, i)) {
                    lc = x
                    break
                }
            }
            if (lc != null) {
                val e = text.indexOf('\n', i)
                val end = if (e < 0) n else e
                mark(Pal.comment, i, end)
                i = end
                continue
            }

            if (c == '#' && s.directives && atLineStart) {
                var j = i + 1
                while (j < n && text[j].isLetter()) j++
                mark(Pal.preproc, i, j)
                val word = text.substring(i + 1, j)
                i = j
                if (word == "include" || word == "tryinclude") {
                    var k = i
                    while (k < n && (text[k] == ' ' || text[k] == '\t')) k++
                    if (k < n && text[k] == '<') {
                        val e = text.indexOf('>', k)
                        val le = text.indexOf('\n', k)
                        if (e > 0 && (le < 0 || e < le)) {
                            mark(Pal.string, k, e + 1)
                            i = e + 1
                        }
                    }
                }
                continue
            }

            if (s.quotes.indexOf(c) >= 0) {
                var j = i + 1
                while (j < n) {
                    val d = text[j]
                    if (d == '\\' && j + 1 < n && text[j + 1] != '\n') {
                        j += 2
                        continue
                    }
                    if (d == c) {
                        j++
                        break
                    }
                    if (d == '\n') break
                    j++
                }
                var style = Pal.string
                if (s.jsonKeys && nextNonBlank(text, j) == ':') style = Pal.variable
                mark(style, i, j)
                i = j
                continue
            }

            if (c == '$' && s.dollarVars && i + 1 < n) {
                val d = text[i + 1]
                var j = i + 1
                if (d == '{') {
                    val e = text.indexOf('}', j)
                    val le = text.indexOf('\n', j)
                    j = if (e > 0 && (le < 0 || e < le)) e + 1 else i + 2
                } else if (d.isLetter() || d == '_') {
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                } else if (d.isDigit() || d in "#?!@*$") {
                    j = i + 2
                }
                if (j > i + 1) {
                    mark(Pal.variable, i, j)
                    i = j
                    continue
                }
            }

            if (c.isDigit() || (c == '.' && i + 1 < n && text[i + 1].isDigit())) {
                val j = if (c == '.') {
                    var k = i + 1
                    while (k < n && text[k].isDigit()) k++
                    k
                } else scanNumberEnd(text, i)
                mark(Pal.number, i, j)
                i = j
                continue
            }

            if (c.isLetter() || c == '_' || (c == '@' && s.tags)) {
                var j = i + 1
                while (j < n && (text[j].isLetterOrDigit() || text[j] == '_' ||
                        (s.dashIdent && (text[j] == '-' || text[j] == '.')))) j++
                val word = text.substring(i, j)
                val key = if (s.ignoreCase) word.lowercase() else word
                val style: SpanStyle? = when {
                    key in s.controls -> Pal.control
                    key in s.keywords -> Pal.keyword
                    key in s.types -> Pal.type
                    key in s.constants -> Pal.constant
                    s.colonKeys && j < n && text[j] == ':' && (j + 1 >= n || text[j + 1] == ' ' || text[j + 1] == '\n' || text[j + 1] == '\r') -> Pal.variable
                    s.tags && j + 1 < n && text[j] == ':' && (text[j + 1].isLetter() || text[j + 1] == '_') &&
                        (word[0].isUpperCase() || word == "bool") -> Pal.type
                    s.calls && nextNonBlank(text, j) == '(' -> Pal.function
                    s.upperConst && word.length >= 2 && word.any { it.isLetter() } &&
                        word.all { it.isUpperCase() || it.isDigit() || it == '_' } -> Pal.constant
                    else -> null
                }
                if (style != null) mark(style, i, j)
                i = j
                continue
            }

            i++
        }
    }
}

private val CONFIG_CONSTANTS = setOf("true", "false", "on", "off", "yes", "no", "null", "none")

private fun AnnotatedString.Builder.configValue(text: String, start: Int, end: Int) {
    var j = start
    while (j < end) {
        val c = text[j]
        if (c == '"' || c == '\'') {
            var k = j + 1
            while (k < end && text[k] != c) k++
            val stop = if (k < end) k + 1 else end
            mark(Pal.string, j, stop)
            j = stop
        } else if (c.isLetter() || c == '_') {
            var k = j + 1
            while (k < end && (text[k].isLetterOrDigit() || text[k] == '_')) k++
            if (text.substring(j, k).lowercase() in CONFIG_CONSTANTS) mark(Pal.constant, j, k)
            j = k
        } else if (c.isDigit()) {
            var k = j + 1
            while (k < end && (text[k].isDigit() || text[k] == '.')) k++
            mark(Pal.number, j, k)
            j = k
        } else j++
    }
}

private fun AnnotatedString.Builder.configLine(text: String, start: Int, rawEnd: Int) {
    var end = rawEnd
    while (end > start && text[end - 1] == '\r') end--
    var i = start
    while (i < end && (text[i] == ' ' || text[i] == '\t')) i++
    if (i >= end) return
    val c = text[i]
    if (c == '#' || c == ';' || text.startsWith("//", i)) {
        mark(Pal.comment, i, end)
        return
    }
    if (c == '[') {
        val r = text.indexOf(']', i)
        if (r in (i + 1) until end) {
            mark(Pal.type, i, r + 1)
            return
        }
    }
    val eqRaw = text.indexOf('=', i)
    val eq = if (eqRaw in 0 until end) eqRaw else -1
    var keyEnd: Int
    val valueStart: Int
    if (eq >= 0) {
        keyEnd = eq
        valueStart = eq + 1
    } else {
        keyEnd = i
        while (keyEnd < end && !text[keyEnd].isWhitespace()) keyEnd++
        valueStart = keyEnd
    }
    while (keyEnd > i && text[keyEnd - 1].isWhitespace()) keyEnd--
    mark(Pal.variable, i, keyEnd)
    configValue(text, valueStart, end)
}

private fun scanConfig(text: String): AnnotatedString {
    val n = text.length
    return buildAnnotatedString {
        append(text)
        var pos = 0
        while (pos < n) {
            var e = text.indexOf('\n', pos)
            if (e < 0) e = n
            configLine(text, pos, e)
            pos = e + 1
        }
    }
}

private val ERROR_WORDS = setOf("error", "fail", "failed", "failure", "fatal", "exception", "crash", "crashed", "denied", "panic", "segfault")
private val WARN_WORDS = setOf("warn", "warning", "deprecated", "timeout", "retry")

private fun scanLog(text: String): AnnotatedString {
    val n = text.length
    return buildAnnotatedString {
        append(text)
        var i = 0
        while (i < n) {
            val c = text[i]
            if (c == '[') {
                var j = i + 1
                while (j < n && j - i < 60 && text[j] != ']' && text[j] != '\n') j++
                if (j < n && text[j] == ']') {
                    mark(Pal.type, i, j + 1)
                    i = j + 1
                    continue
                }
                i++
            } else if (c.isLetter() || c == '_') {
                var j = i + 1
                while (j < n && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                val w = text.substring(i, j).lowercase()
                if (w in ERROR_WORDS) mark(Pal.error, i, j)
                else if (w in WARN_WORDS) mark(Pal.warn, i, j)
                i = j
            } else if (c.isDigit()) {
                var j = i + 1
                while (j < n && (text[j].isDigit() || text[j] == ':' || text[j] == '.' || text[j] == '-' || text[j] == '/')) j++
                mark(Pal.number, i, j)
                i = j
            } else i++
        }
    }
}

private fun scanMarkup(text: String): AnnotatedString {
    val n = text.length
    return buildAnnotatedString {
        append(text)
        var i = 0
        while (i < n) {
            if (text.startsWith("<!--", i)) {
                val e = text.indexOf("-->", i + 4)
                val end = if (e < 0) n else e + 3
                mark(Pal.comment, i, end)
                i = end
                continue
            }
            if (text[i] == '<' && i + 1 < n && (text[i + 1].isLetter() || text[i + 1] in "/?!")) {
                var j = i + 1
                if (text[j] in "/?!") j++
                while (j < n && (text[j].isLetterOrDigit() || text[j] in ":-_.")) j++
                mark(Pal.tag, i, j)
                while (j < n && text[j] != '>') {
                    val ch = text[j]
                    if (ch == '"' || ch == '\'') {
                        val e = text.indexOf(ch, j + 1)
                        val end = if (e < 0) n else e + 1
                        mark(Pal.string, j, end)
                        j = end
                    } else if (ch.isLetter() || ch == '_' || ch == ':') {
                        var k = j + 1
                        while (k < n && (text[k].isLetterOrDigit() || text[k] in ":-_.")) k++
                        mark(Pal.variable, j, k)
                        j = k
                    } else j++
                }
                if (j < n) {
                    val closeStart = if (text[j - 1] == '/' || text[j - 1] == '?') j - 1 else j
                    mark(Pal.tag, closeStart, j + 1)
                    i = j + 1
                } else i = n
                continue
            }
            i++
        }
    }
}

private fun AnnotatedString.Builder.markdownInline(text: String, start: Int, end: Int) {
    var i = start
    while (i < end) {
        if (text[i] == '`') {
            val e = text.indexOf('`', i + 1)
            if (e in (i + 1) until end) {
                mark(Pal.string, i, e + 1)
                i = e + 1
                continue
            }
        }
        i++
    }
}

private fun scanMarkdown(text: String): AnnotatedString {
    val n = text.length
    return buildAnnotatedString {
        append(text)
        var pos = 0
        var fenced = false
        while (pos < n) {
            var e = text.indexOf('\n', pos)
            if (e < 0) e = n
            var i = pos
            while (i < e && (text[i] == ' ' || text[i] == '\t')) i++
            when {
                text.startsWith("```", i) -> {
                    mark(Pal.comment, pos, e)
                    fenced = !fenced
                }
                fenced -> mark(Pal.string, pos, e)
                i < e && text[i] == '#' -> mark(Pal.heading, pos, e)
                i + 1 < e && (text[i] == '-' || text[i] == '*' || text[i] == '+') && text[i + 1] == ' ' -> {
                    mark(Pal.keyword, i, i + 1)
                    markdownInline(text, i + 1, e)
                }
                i < e && text[i].isDigit() -> {
                    var k = i
                    while (k < e && text[k].isDigit()) k++
                    if (k < e && text[k] == '.') mark(Pal.keyword, i, k + 1)
                    markdownInline(text, k, e)
                }
                i < e && text[i] == '>' -> mark(Pal.comment, pos, e)
                else -> markdownInline(text, pos, e)
            }
            pos = e + 1
        }
    }
}

object SyntaxHighlighter {
    fun highlight(text: String, lang: CodeLang): AnnotatedString = runCatching {
        when (lang) {
            CodeLang.PAWN -> scan(text, PAWN)
            CodeLang.CLIKE -> scan(text, CLIKE)
            CodeLang.JSON -> scan(text, JSON)
            CodeLang.SHELL -> scan(text, SHELL)
            CodeLang.YAML -> scan(text, YAML)
            CodeLang.SQL -> scan(text, SQL)
            CodeLang.LUA -> scan(text, LUA)
            CodeLang.CONFIG -> scanConfig(text)
            CodeLang.LOG -> scanLog(text)
            CodeLang.MARKUP -> scanMarkup(text)
            CodeLang.MARKDOWN -> scanMarkdown(text)
            CodeLang.PLAIN -> AnnotatedString(text)
        }
    }.getOrElse { AnnotatedString(text) }
}
