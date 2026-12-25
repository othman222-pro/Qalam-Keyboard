package com.qalam.keyboard.common

/**
 * Protects technical strings, Linux/terminal commands, URLs, file paths,
 * flags, and code identifiers from destructive autocorrection.
 */
object TextGuard {
    private val URL_REGEX = Regex("^(https?://|ftp://|www\\.|[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,})", RegexOption.IGNORE_CASE)
    private val DOMAIN_REGEX = Regex("^[a-zA-Z0-9\\-]+\\.(com|org|net|io|dev|edu|gov|me|co|ye|sa|eg|app|ai|git)(/.*)?$", RegexOption.IGNORE_CASE)
    private val FILE_PATH_REGEX = Regex("^(/|\\./|\\.\\./|~/|[a-zA-Z]:\\\\).+")
    private val FLAG_REGEX = Regex("^--?[a-zA-Z0-9][a-zA-Z0-9\\-_]*")
    private val CODE_CHARS = setOf('_', '/', '\\', ':', ';', '=', '$', '{', '}', '[', ']', '<', '>', '|', '&', '*', '#', '~', '`', '^', '@', '%')

    private val COMMON_COMMANDS = setOf(
        "ls", "cd", "pwd", "cp", "mv", "rm", "mkdir", "rmdir", "cat", "less", "more",
        "grep", "rg", "find", "chmod", "chown", "sudo", "apt", "pkg", "pip", "pip3",
        "npm", "npx", "yarn", "pnpm", "node", "python", "python3", "java", "javac",
        "kotlin", "kotlinc", "gradle", "gradlew", "git", "gh", "ssh", "scp", "curl",
        "wget", "tar", "zip", "unzip", "gzip", "ps", "top", "htop", "kill", "df", "du",
        "free", "uname", "whoami", "echo", "export", "source", "alias", "tmux", "vim",
        "nano", "sed", "awk", "sort", "uniq", "head", "tail", "wc", "diff", "patch",
        "docker", "kubectl", "adb", "fastboot", "termux", "bash", "zsh", "sh", "man",
        "systemctl", "journalctl", "ping", "ip", "ifconfig", "netstat", "ss", "jq"
    )

    fun isProtectedFromAutocorrect(token: String, isTerminalOrCodeContext: Boolean = false): Boolean {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return true
        if (isTerminalOrCodeContext) return true
        if (URL_REGEX.containsMatchIn(trimmed)) return true
        if (DOMAIN_REGEX.matches(trimmed)) return true
        if (FILE_PATH_REGEX.matches(trimmed)) return true
        if (FLAG_REGEX.matches(trimmed)) return true
        if (trimmed.any { it in CODE_CHARS }) return true
        if (trimmed.any { it.isDigit() }) return true
        if (trimmed.lowercase() in COMMON_COMMANDS) return true
        // Mixed camelCase or PascalCase identifier (e.g., InputMethodService, sendKeyEvent)
        if (trimmed.length >= 3 && trimmed.drop(1).any { it.isUpperCase() } && trimmed.any { it.isLowerCase() }) {
            return true
        }
        // ALL_CAPS abbreviations/constants (e.g., API, JDK, RTL, APK)
        if (trimmed.length in 2..6 && trimmed.all { it in 'A'..'Z' }) {
            return true
        }
        return false
    }

    fun isUrl(text: String): Boolean {
        val t = text.trim()
        return URL_REGEX.containsMatchIn(t) || DOMAIN_REGEX.matches(t)
    }

    fun isCodeOrCommand(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        val firstToken = t.split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty()
        if (firstToken in COMMON_COMMANDS) return true
        if (t.contains("&&") || t.contains("||") || t.contains(" | ") || t.contains("./")) return true
        if (t.contains("{") && t.contains("}") || t.contains("()")) return true
        if (t.startsWith("http://") || t.startsWith("https://")) return false
        return t.contains(";\n") || t.contains("fun ") || t.contains("def ") || t.contains("import ") || t.contains("class ")
    }
}
