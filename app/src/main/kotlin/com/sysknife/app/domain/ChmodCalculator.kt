package com.sysknife.app.domain

data class PermissionBits(
  val read: Boolean = false,
  val write: Boolean = false,
  val execute: Boolean = false,
) {
  val octalDigit: Int
    get() = (if (read) 4 else 0) + (if (write) 2 else 0) + (if (execute) 1 else 0)

  fun toSymbolicFragment(): String = buildString {
    if (read) append('r')
    if (write) append('w')
    if (execute) append('x')
  }

  companion object {
    fun fromOctalDigit(digit: Int): PermissionBits =
      PermissionBits(
        read = (digit and 4) != 0,
        write = (digit and 2) != 0,
        execute = (digit and 1) != 0,
      )
  }
}

data class SpecialBits(
  val suid: Boolean = false,
  val sgid: Boolean = false,
  val sticky: Boolean = false,
) {
  val octalDigit: Int
    get() = (if (suid) 4 else 0) + (if (sgid) 2 else 0) + (if (sticky) 1 else 0)

  val hasAny: Boolean
    get() = suid || sgid || sticky

  companion object {
    fun fromOctalDigit(digit: Int): SpecialBits =
      SpecialBits(
        suid = (digit and 4) != 0,
        sgid = (digit and 2) != 0,
        sticky = (digit and 1) != 0,
      )
  }
}

enum class ChmodAdvisoryLevel {
  INFO,
  WARNING,
  DANGER,
}

data class ChmodAdvisory(
  val level: ChmodAdvisoryLevel,
  val title: String,
  val detail: String,
)

data class ChmodPreset(
  val octal: String,
  val label: String,
  val description: String,
  val isDirectory: Boolean = false,
)

data class ChmodState(
  val special: SpecialBits = SpecialBits(),
  val owner: PermissionBits = PermissionBits(read = true, write = true, execute = true),
  val group: PermissionBits = PermissionBits(read = true, write = false, execute = true),
  val other: PermissionBits = PermissionBits(read = true, write = false, execute = true),
  val isDirectory: Boolean = false,
  val targetPath: String = "script.sh",
) {
  val octal3: String
    get() = "${owner.octalDigit}${group.octalDigit}${other.octalDigit}"

  val octal4: String
    get() = "${special.octalDigit}$octal3"

  val displayOctal: String
    get() = if (special.hasAny) octal4 else octal3

  /** Formats the 10-character `ls -l` permission string, e.g. `-rwxr-xr-x` or `drwxrwxrwt`. */
  val lsLongFormat: String
    get() {
      val typeChar = if (isDirectory) 'd' else '-'
      val oExec =
        when {
          special.suid && owner.execute -> 's'
          special.suid && !owner.execute -> 'S'
          owner.execute -> 'x'
          else -> '-'
        }
      val gExec =
        when {
          special.sgid && group.execute -> 's'
          special.sgid && !group.execute -> 'S'
          group.execute -> 'x'
          else -> '-'
        }
      val tExec =
        when {
          special.sticky && other.execute -> 't'
          special.sticky && !other.execute -> 'T'
          other.execute -> 'x'
          else -> '-'
        }

      return buildString {
        append(typeChar)
        append(if (owner.read) 'r' else '-')
        append(if (owner.write) 'w' else '-')
        append(oExec)
        append(if (group.read) 'r' else '-')
        append(if (group.write) 'w' else '-')
        append(gExec)
        append(if (other.read) 'r' else '-')
        append(if (other.write) 'w' else '-')
        append(tExec)
      }
    }

  /** Formats symbolic `chmod` syntax, e.g. `u=rwx,g=rx,o=rx` (plus special bit clauses). */
  val symbolicClause: String
    get() {
      val parts = mutableListOf<String>()
      parts += "u=${owner.toSymbolicFragment()}"
      parts += "g=${group.toSymbolicFragment()}"
      parts += "o=${other.toSymbolicFragment()}"
      if (special.suid) parts += "u+s"
      if (special.sgid) parts += "g+s"
      if (special.sticky) parts += "+t"
      return parts.joinToString(",")
    }

  val numericCommand: String
    get() = "chmod $displayOctal ${targetPath.ifBlank { "file" }}"

  val recursiveCommand: String
    get() = "chmod -R $displayOctal ${targetPath.ifBlank { "/path/to/dir" }}"

  val symbolicCommand: String
    get() = "chmod $symbolicClause ${targetPath.ifBlank { "file" }}"

  /** Equivalent `umask` to produce these permissions for newly created files (base 666) or dirs (base 777). */
  val equivalentUmask: String
    get() {
      val base = if (isDirectory) 0b111_111_111 else 0b110_110_110
      val perm = (owner.octalDigit shl 6) or (group.octalDigit shl 3) or other.octalDigit
      val mask = base and perm.inv()
      val u = (mask shr 6) and 7
      val g = (mask shr 3) and 7
      val o = mask and 7
      return "0$u$g$o"
    }

  val advisories: List<ChmodAdvisory>
    get() {
      val list = mutableListOf<ChmodAdvisory>()
      if (owner.octalDigit == 7 && group.octalDigit == 7 && other.octalDigit == 7 && !special.sticky) {
        list +=
          ChmodAdvisory(
            level = ChmodAdvisoryLevel.DANGER,
            title = "Avoid 777 in production",
            detail = "Grants full read, write, and execute access to every local user. Prefer 755 (public) or 750 (group).",
          )
      } else if (other.write && !special.sticky) {
        list +=
          ChmodAdvisory(
            level = ChmodAdvisoryLevel.DANGER,
            title = "World-writable without Sticky Bit",
            detail = "Any local user can overwrite or delete this target. Add the Sticky Bit (1xxx) for shared drop directories.",
          )
      }

      if (special.suid) {
        list +=
          ChmodAdvisory(
            level = ChmodAdvisoryLevel.WARNING,
            title = "SUID privilege escalation surface",
            detail = "Executes with the file owner's UID (often root). Verify the binary is trusted and non-writable by others.",
          )
      }

      if (special.suid && !owner.execute) {
        list +=
          ChmodAdvisory(
            level = ChmodAdvisoryLevel.WARNING,
            title = "SUID set without owner execute (S)",
            detail = "Uppercase 'S' means the SUID bit is set but the owner cannot execute the file.",
          )
      }

      if (!isDirectory && (octal4 == "0600" || octal4 == "0400")) {
        list +=
          ChmodAdvisory(
            level = ChmodAdvisoryLevel.INFO,
            title = "SSH private key compliant",
            detail = "OpenSSH accepts 600 or 400 for private keys (~/.ssh/id_ed25519) because group and others have no access.",
          )
      }

      return list
    }

  fun toMarkdownSummary(): String =
    """
    |### Linux chmod Summary
    |- **Octal:** `$displayOctal` (`$octal4`)
    |- **Symbolic (`ls -l`):** `$lsLongFormat`
    |- **Command:** `$numericCommand`
    |- **Symbolic Command:** `$symbolicCommand`
    |- **Equivalent umask (${if (isDirectory) "dir" else "file"}):** `$equivalentUmask`
    """.trimMargin()
}

object ChmodCalculator {
  val presets: List<ChmodPreset> =
    listOf(
      ChmodPreset("755", "755 Executable / Dir", "Owner rwx, Group/Other rx — scripts & web dirs", isDirectory = false),
      ChmodPreset("644", "644 Standard File", "Owner rw, Group/Other r — configs & HTML", isDirectory = false),
      ChmodPreset("600", "600 SSH Private Key", "Owner rw only — ~/.ssh/id_ed25519 & .env", isDirectory = false),
      ChmodPreset("400", "400 Read-Only Key", "Owner read-only — immutable secrets/PEM", isDirectory = false),
      ChmodPreset("700", "700 Private Dir", "Owner full access only — ~/.ssh directory", isDirectory = true),
      ChmodPreset("750", "750 Service Dir", "Owner rwx, Group rx, Other none — app dirs", isDirectory = true),
      ChmodPreset("664", "664 Team File", "Owner & Group rw, Other r — shared repos", isDirectory = false),
      ChmodPreset("1777", "1777 Sticky /tmp", "All rwx + Sticky Bit — users delete only own files", isDirectory = true),
      ChmodPreset("2775", "2775 SGID Team Dir", "New files inherit directory's group automatically", isDirectory = true),
      ChmodPreset("4755", "4755 SUID Binary", "Runs with file owner's UID (e.g. /usr/bin/passwd)", isDirectory = false),
    )

  /**
   * Parses a 3- or 4-digit octal string (e.g. "755", "0644", "4755") into a [ChmodState].
   * Returns null if input contains non-octal characters or invalid length.
   */
  fun parseOctal(
    input: String,
    isDirectory: Boolean = false,
    targetPath: String = "script.sh",
  ): ChmodState? {
    val trimmed = input.trim()
    if (trimmed.length !in 3..4) return null
    if (!trimmed.all { it in '0'..'7' }) return null

    val padded = trimmed.padStart(4, '0')
    val specialDigit = padded[0].digitToInt()
    val ownerDigit = padded[1].digitToInt()
    val groupDigit = padded[2].digitToInt()
    val otherDigit = padded[3].digitToInt()

    return ChmodState(
      special = SpecialBits.fromOctalDigit(specialDigit),
      owner = PermissionBits.fromOctalDigit(ownerDigit),
      group = PermissionBits.fromOctalDigit(groupDigit),
      other = PermissionBits.fromOctalDigit(otherDigit),
      isDirectory = isDirectory,
      targetPath = targetPath,
    )
  }
}
