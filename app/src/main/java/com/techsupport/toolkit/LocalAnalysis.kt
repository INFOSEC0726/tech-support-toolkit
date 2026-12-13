package com.techsupport.toolkit

import com.google.re2j.Pattern
import java.util.Locale

internal val localAnalysisTools = listOf(
    Tool(72,"Password Strength Checker","पासवर्ड मज़बूती जाँचें",Category.Security,listOf(Field("Password","पासवर्ड"))) {
        assessPassword(it.single())
    },
    Tool(124,"Regular Expression Tester","रेगुलर एक्सप्रेशन जाँच",Category.Developer,
        listOf(Field("RE2 expression","RE2 पैटर्न"),Field("Text","पाठ"))) {
        regexReport(it[0],it[1])
    }
)

internal fun assessPassword(password:String):String {
    val length=password.codePointCount(0,password.length)
    require(length in 1..1024) { "Enter 1–1,024 characters." }
    val lower=password.lowercase(Locale.ROOT)
    val common=setOf("password","passw0rd","qwerty","letmein","admin","welcome","123456","12345678","iloveyou","abc123")
    val base=lower.trimEnd { it.isDigit() || !it.isLetterOrDigit() }
    val predictable=lower in common || base in common || lower.toSet().size<=2 ||
        listOf("abcdefghijklmnopqrstuvwxyz","01234567890123456789","qwertyuiopasdfghjklzxcvbnm").any { it.contains(lower) || it.reversed().contains(lower) }
    val grade=when {
        predictable || length<10 -> "Weak"
        length<14 -> "Fair"
        else -> "Stronger"
    }
    val tips=mutableListOf<String>()
    if(length<16) tips.add("Use at least 16 characters or several randomly selected words.")
    if(predictable) tips.add("Avoid common passwords, short sequences and repeated characters.")
    tips.add("Use a unique password for each account.")
    return "$grade · $length characters\nLocal heuristic\n\n"+tips.joinToString("\n")
}

internal fun regexReport(expression:String,input:String):String {
    require(expression.length in 1..2048 && input.length<=32768)
    val matcher=Pattern.compile(expression).matcher(input)
    val result=StringBuilder()
    var matches=0
    while(matcher.find()) {
        if(matches==100) { result.append("\nShowing the first 100 matches.");break }
        if(matches>0) result.append('\n')
        val value=matcher.group().take(160).replace("\n","\\n").replace("\r","\\r")
        result.append("${matches+1}. [${matcher.start()}, ${matcher.end()}) $value")
        matches++
    }
    return result.toString().ifEmpty { "No matches." }
}
